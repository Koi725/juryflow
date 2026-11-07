package pt.ua.juryflow.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import pt.ua.juryflow.auth.RateLimitProperties;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pt.ua.juryflow.ApiIntegrationTest;

/** Own context: the per-address limit is lowered to 3 failures. */
@Import(AddressRateLimitIT.LowLimit.class)
class AddressRateLimitIT extends ApiIntegrationTest {

    @TestConfiguration
    static class LowLimit {
        @Bean
        @Primary
        RateLimitProperties lowAddressLimit() {
            return new RateLimitProperties(5, 3, Duration.ofMinutes(15));
        }
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private static String json(String username) {
        return "{\"username\":\"" + username + "\",\"password\":\"wrong\"}";
    }

    @Test
    void anAddressThatKeepsFailingIsBlockedWhateverTheUsername() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/auth/login").with(from("10.20.30.40")).contentType(MediaType.APPLICATION_JSON)
                            .content(json("nobody-" + unique())))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/auth/login").with(from("10.20.30.40")).contentType(MediaType.APPLICATION_JSON)
                        .content(json("someone-else-" + unique())))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
        // another address is unaffected
        mvc.perform(post("/api/auth/login").with(from("10.20.30.41")).contentType(MediaType.APPLICATION_JSON)
                        .content(json("nobody-" + unique())))
                .andExpect(status().isUnauthorized());
    }
}
