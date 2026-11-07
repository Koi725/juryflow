package pt.ua.juryflow.auth;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Addresses or CIDR ranges of reverse proxies whose X-Forwarded-For header may be believed.
 * Empty (the default) means no proxy is trusted and the socket address is always used.
 */
@ConfigurationProperties("juryflow.auth")
public record TrustedProxyProperties(@DefaultValue List<String> trustedProxies) {
}
