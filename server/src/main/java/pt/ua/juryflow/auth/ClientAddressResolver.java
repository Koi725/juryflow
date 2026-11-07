package pt.ua.juryflow.auth;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

/**
 * Finds the address a request really came from, for rate limiting.
 *
 * <p>X-Forwarded-For is only read when the direct peer is a trusted proxy. The header is then walked from the right
 * (the entries added by our own proxies) and the first address that is not itself a trusted proxy is the client.
 * Entries further left are supplied by the client and are never used. Anything unexpected falls back to the socket
 * address.
 */
@Component
public class ClientAddressResolver {

    static final String FORWARDED_FOR = "X-Forwarded-For";

    /** Only literal IPv4/IPv6 text reaches the matcher, so no host name is ever resolved. */
    private static final Pattern LITERAL_ADDRESS = Pattern.compile("[0-9a-fA-F:.]{2,45}");

    private final List<IpAddressMatcher> trusted;

    public ClientAddressResolver(TrustedProxyProperties properties) {
        this.trusted = properties.trustedProxies().stream()
                .map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .map(ClientAddressResolver::matcherFor)
                .toList();
    }

    public String resolve(HttpServletRequest request) {
        String peer = request.getRemoteAddr();
        if (!isTrusted(peer)) {
            return peer;
        }
        String header = request.getHeader(FORWARDED_FOR);
        if (header == null || header.isBlank()) {
            return peer;
        }
        String[] hops = header.split(",", -1);
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();
            if (!LITERAL_ADDRESS.matcher(hop).matches()) {
                return peer;
            }
            if (!isTrusted(hop)) {
                return hop;
            }
        }
        return peer;
    }

    private boolean isTrusted(String address) {
        if (address == null || !LITERAL_ADDRESS.matcher(address).matches()) {
            return false;
        }
        return trusted.stream().anyMatch(matcher -> matcher.matches(address));
    }

    private static IpAddressMatcher matcherFor(String entry) {
        String ip = entry.contains("/") ? entry.substring(0, entry.indexOf('/')) : entry;
        if (!LITERAL_ADDRESS.matcher(ip).matches()) {
            throw new IllegalArgumentException("TRUSTED_PROXIES entry is not an IP address or CIDR range: " + entry);
        }
        return new IpAddressMatcher(entry);
    }
}
