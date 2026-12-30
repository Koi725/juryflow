package pt.ua.juryflow.client.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import javax.net.ssl.SSLHandshakeException;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.support.StubServer;

class ConnectionProbeTest {

    private static final String HEALTH_UP = "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.1\"}";

    @Test
    void healthyServerIsConnected() {
        try (StubServer server = new StubServer().on("GET", "/api/health", 200, HEALTH_UP)) {
            assertThat(new ConnectionProbe().check(server.baseUrl())).isEqualTo(ConnectionCheck.CONNECTED);
            assertThat(new ConnectionProbe().check(server.baseUrl() + "/ ")).isEqualTo(ConnectionCheck.CONNECTED);
            assertThat(server.lastRequest().path()).isEqualTo("/api/health");
        }
    }

    @Test
    void healthBodyWithDatabaseDownIsReportedApart() {
        try (StubServer server = new StubServer()
                .on("GET", "/api/health", 503, "{\"status\":\"DOWN\",\"database\":\"DOWN\",\"version\":\"1.2.1\"}")) {
            assertThat(new ConnectionProbe().check(server.baseUrl())).isEqualTo(ConnectionCheck.DATABASE_DOWN);
        }
    }

    @Test
    void anotherWebsiteIsNotJuryFlow() {
        try (StubServer missing = new StubServer();
             StubServer html = new StubServer().on("GET", "/api/health", 200, "<html>Welcome</html>");
             StubServer empty = new StubServer().on("GET", "/api/health", 204, null);
             StubServer wrongShape = new StubServer().on("GET", "/api/health", 200, "{\"ok\":true}");
             StubServer list = new StubServer().on("GET", "/api/health", 200, "[1,2]");
             StubServer failing = new StubServer().on("GET", "/api/health", 500, HEALTH_UP)) {
            ConnectionProbe probe = new ConnectionProbe();
            assertThat(probe.check(missing.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW);
            assertThat(probe.check(html.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW);
            assertThat(probe.check(empty.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW);
            assertThat(probe.check(wrongShape.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW);
            assertThat(probe.check(list.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW);
            assertThat(probe.check(failing.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW);
        }
    }

    @Test
    void closedPortCannotBeReached() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        assertThat(new ConnectionProbe().check("http://127.0.0.1:" + port)).isEqualTo(ConnectionCheck.CANNOT_REACH);
    }

    @Test
    void badAddressesCannotBeReached() {
        ConnectionProbe probe = new ConnectionProbe(Duration.ofSeconds(2));
        assertThat(probe.check("not a url")).isEqualTo(ConnectionCheck.CANNOT_REACH);
        assertThat(probe.check("")).isEqualTo(ConnectionCheck.CANNOT_REACH);
        assertThat(probe.check("http://no-such-host.invalid")).isEqualTo(ConnectionCheck.CANNOT_REACH);
    }

    @Test
    void silentServerEndsWithinTheTimeout() throws IOException {
        try (ServerSocket silent = new ServerSocket(0)) {
            long start = System.nanoTime();
            ConnectionCheck result = new ConnectionProbe(Duration.ofMillis(500)).check("http://127.0.0.1:" + silent.getLocalPort());
            Duration took = Duration.ofNanos(System.nanoTime() - start);
            assertThat(result).isEqualTo(ConnectionCheck.CANNOT_REACH);
            assertThat(took).isLessThan(Duration.ofSeconds(4));
        }
    }

    @Test
    void certificateProblemIsRecognisedAnywhereInTheCauseChain() {
        ConnectionProbe direct = new ConnectionProbe(Duration.ofSeconds(1), request -> {
            throw new SSLHandshakeException("PKIX path building failed");
        });
        ConnectionProbe wrapped = new ConnectionProbe(Duration.ofSeconds(1), request -> {
            throw new IOException("send failed", new SSLHandshakeException("bad certificate"));
        });
        ConnectionProbe timeout = new ConnectionProbe(Duration.ofSeconds(1), request -> {
            throw new HttpTimeoutException("request timed out");
        });
        assertThat(direct.check("https://juryflow.example.com")).isEqualTo(ConnectionCheck.CERTIFICATE);
        assertThat(wrapped.check("https://juryflow.example.com")).isEqualTo(ConnectionCheck.CERTIFICATE);
        assertThat(timeout.check("https://juryflow.example.com")).isEqualTo(ConnectionCheck.CANNOT_REACH);
    }

    @Test
    void everyResultHasPlainWords() {
        for (ConnectionCheck check : ConnectionCheck.values()) {
            assertThat(check.message()).isNotBlank().doesNotContain("Exception", "HTTP", "SSL", "404");
        }
        assertThat(ConnectionCheck.CONNECTED.isConnected()).isTrue();
        assertThat(ConnectionCheck.CERTIFICATE.isConnected()).isFalse();
    }
}
