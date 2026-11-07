package pt.ua.juryflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientAddressResolverTest {

    private static ClientAddressResolver resolver(String... trusted) {
        return new ClientAddressResolver(new TrustedProxyProperties(List.of(trusted)));
    }

    private static MockHttpServletRequest request(String peer, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(peer);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    void withNoTrustedProxyTheHeaderIsIgnored() {
        assertThat(resolver().resolve(request("203.0.113.9", "1.2.3.4"))).isEqualTo("203.0.113.9");
    }

    @Test
    void anUntrustedPeerCannotSpoofItsAddress() {
        assertThat(resolver("10.0.0.0/8").resolve(request("198.51.100.7", "1.2.3.4, 5.6.7.8"))).isEqualTo("198.51.100.7");
    }

    @Test
    void aTrustedPeerGetsTheForwardedClientAddress() {
        assertThat(resolver("10.0.0.5").resolve(request("10.0.0.5", "203.0.113.20"))).isEqualTo("203.0.113.20");
    }

    @Test
    void aTrustedPeerWithoutTheHeaderIsItsOwnAddress() {
        assertThat(resolver("127.0.0.1").resolve(request("127.0.0.1", null))).isEqualTo("127.0.0.1");
        assertThat(resolver("127.0.0.1").resolve(request("127.0.0.1", "  "))).isEqualTo("127.0.0.1");
    }

    @Test
    void entriesTheClientPrependedAreNeverUsed() {
        // the client sent "9.9.9.9"; our proxy appended the real peer
        assertThat(resolver("10.0.0.5").resolve(request("10.0.0.5", "9.9.9.9, 203.0.113.20"))).isEqualTo("203.0.113.20");
    }

    @Test
    void chainedTrustedProxiesAreSkippedFromTheRight() {
        ClientAddressResolver resolver = resolver("10.0.0.0/8", "192.168.1.1");
        assertThat(resolver.resolve(request("10.1.1.1", "203.0.113.20, 10.2.2.2, 192.168.1.1"))).isEqualTo("203.0.113.20");
    }

    @Test
    void ifEveryHopIsTrustedThePeerIsUsed() {
        assertThat(resolver("10.0.0.0/8").resolve(request("10.0.0.1", "10.0.0.2, 10.0.0.3"))).isEqualTo("10.0.0.1");
    }

    @Test
    void aMalformedHeaderFallsBackToThePeerWithoutResolvingNames() {
        ClientAddressResolver resolver = resolver("10.0.0.1");
        assertThat(resolver.resolve(request("10.0.0.1", "not-an-ip"))).isEqualTo("10.0.0.1");
        assertThat(resolver.resolve(request("10.0.0.1", "203.0.113.20, evil.example.com"))).isEqualTo("10.0.0.1");
        assertThat(resolver.resolve(request("10.0.0.1", "203.0.113.20,"))).isEqualTo("10.0.0.1");
    }

    @Test
    void cidrAndIpv6Work() {
        ClientAddressResolver resolver = resolver("fd00::/8", "172.16.0.0/12");
        assertThat(resolver.resolve(request("fd00::1", "2001:db8::7"))).isEqualTo("2001:db8::7");
        assertThat(resolver.resolve(request("172.20.1.1", "203.0.113.1"))).isEqualTo("203.0.113.1");
        assertThat(resolver.resolve(request("172.32.1.1", "203.0.113.1"))).isEqualTo("172.32.1.1");
    }

    @Test
    void anInvalidConfiguredEntryFailsAtStartup() {
        assertThatThrownBy(() -> resolver("proxy.internal")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("proxy.internal");
        assertThatThrownBy(() -> resolver("host/24")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void blankEntriesAreIgnored() {
        assertThat(resolver(" ", "").resolve(request("10.0.0.1", "1.2.3.4"))).isEqualTo("10.0.0.1");
    }
}
