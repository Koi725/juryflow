package pt.ua.juryflow.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Failed-login limits. The per-address limit is higher because many students may share one campus address. */
@ConfigurationProperties("juryflow.auth.rate-limit")
public record RateLimitProperties(
        @DefaultValue("5") int maxFailuresPerUsername,
        @DefaultValue("20") int maxFailuresPerAddress,
        @DefaultValue("15m") Duration window) {
}
