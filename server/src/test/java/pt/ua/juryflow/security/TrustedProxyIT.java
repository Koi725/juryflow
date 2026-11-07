package pt.ua.juryflow.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.assertThat;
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

    @Autowired
    private JdbcTemplate jdbc;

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

    @Test
    void theAuditLogStoresTheResolvedClientAddress() throws Exception {
        String viaProxy = "audit-" + unique();
        String direct = "audit-" + unique();
        mvc.perform(post("/api/auth/login").with(peer("10.1.1.3")).header("X-Forwarded-For", "9.9.9.9, 203.0.113.77")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + viaProxy + "\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").with(peer("198.51.100.80")).header("X-Forwarded-For", "203.0.113.78")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + direct + "\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForObject("select address from auth_events where username = ?", String.class, viaProxy))
                .isEqualTo("203.0.113.77");
        assertThat(jdbc.queryForObject("select address from auth_events where username = ?", String.class, direct))
                .isEqualTo("198.51.100.80");
    }
}
