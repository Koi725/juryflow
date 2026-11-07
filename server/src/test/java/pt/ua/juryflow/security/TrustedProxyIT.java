package pt.ua.juryflow.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pt.ua.juryflow.ApiIntegrationTest;
import pt.ua.juryflow.auth.RateLimitProperties;
import pt.ua.juryflow.auth.TrustedProxyProperties;

/** Own context: 3 failures per address, and the proxy 10.0.0.0/8 is trusted. */
@Import(TrustedProxyIT.Config.class)
class TrustedProxyIT extends ApiIntegrationTest {

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        RateLimitProperties lowAddressLimit() {
            return new RateLimitProperties(50, 3, Duration.ofMinutes(15));
        }

        @Bean
        @Primary
        TrustedProxyProperties trustedProxies() {
            return new TrustedProxyProperties(List.of("10.0.0.0/8"));
        }
    }

    private static RequestPostProcessor peer(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private void failLogin(String peer, String forwardedFor, int expectedStatus) throws Exception {
        var request = post("/api/auth/login").with(peer(peer)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"nobody-" + unique() + "\",\"password\":\"wrong\"}");
        if (forwardedFor != null) {
            request.header("X-Forwarded-For", forwardedFor);
        }
        var result = mvc.perform(request).andExpect(status().is(expectedStatus));
        if (expectedStatus == 429) {
            result.andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
        }
    }

    @Test
    void behindATrustedProxyEachRealClientHasItsOwnCounter() throws Exception {
        for (int i = 0; i < 3; i++) {
            failLogin("10.1.1.1", "203.0.113.50", 401);
        }
        failLogin("10.1.1.1", "203.0.113.50", 429);
        // another client through the same proxy, and the proxy itself without a header, are not blocked
        failLogin("10.1.1.1", "203.0.113.51", 401);
        failLogin("10.1.1.1", null, 401);
    }

    @Test
    void aClientCannotEscapeTheLimitByPrependingForwardedAddresses() throws Exception {
        for (int i = 0; i < 3; i++) {
            failLogin("10.1.1.2", "9.9.9." + i + ", 203.0.113.60", 401);
        }
        failLogin("10.1.1.2", "9.9.9.200, 203.0.113.60", 429);
    }

    @Test
    void anUntrustedPeerIsLimitedBySocketAddressWhateverTheHeaderSays() throws Exception {
        for (int i = 0; i < 3; i++) {
            failLogin("198.51.100.70", "203.0.113." + (100 + i), 401);
        }
        failLogin("198.51.100.70", "203.0.113.200", 429);
        // a header naming the blocked address does not hurt anyone else
        failLogin("198.51.100.71", "198.51.100.70", 401);
    }
}
