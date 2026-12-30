package pt.ua.juryflow.client.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.config.AppConfig;
import pt.ua.juryflow.client.common.config.AppConfig.Local;
import pt.ua.juryflow.client.common.config.AppConfig.Mode;
import pt.ua.juryflow.client.support.StubServer;

class StartupBoundedTest {

    @TempDir
    Path tmp;

    @AfterEach
    void stop() {
        StartupCoordinator.shutdown();
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    @Test
    void remoteNobodyListeningEndsInBoundedTimeWithServerDown() throws Exception {
        AppConfig config = new AppConfig(Mode.REMOTE, "http://127.0.0.1:" + freePort(), null, null);
        long start = System.nanoTime();
        assertThatThrownBy(() -> StartupCoordinator.prepare(config, m -> { }, Duration.ofSeconds(1)))
                .isInstanceOfSatisfying(LocalServerException.class,
                        e -> assertThat(StartupProblem.from(e).kind())
                                .isIn(StartupProblem.Kind.SERVER_DOWN, StartupProblem.Kind.TIMEOUT));
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(15));
    }

    @Test
    void remoteBadAddressEndsAsWrongAddress() {
        AppConfig config = new AppConfig(Mode.REMOTE, "http://no such host", null, null);
        assertThatThrownBy(() -> StartupCoordinator.prepare(config, m -> { }, Duration.ofMillis(600)))
                .isInstanceOfSatisfying(LocalServerException.class,
                        e -> assertThat(StartupProblem.from(e).kind()).isEqualTo(StartupProblem.Kind.WRONG_ADDRESS));
    }

    @Test
    void remoteAnyAnswerEndsTheWaitAtOnce() {
        try (StubServer stub = new StubServer().on("GET", "/api/health", 503, "{\"status\":\"DOWN\"}")) {
            assertThat(StartupCoordinator.prepare(new AppConfig(Mode.REMOTE, stub.baseUrl(), null, null), m -> { }, Duration.ofSeconds(2)))
                    .isEqualTo(stub.baseUrl());
        }
    }

    @Test
    void localStartupTimeoutIsHonouredAndNothingKeepsRunning() throws Exception {
        int port = freePort();
        Path jar = tmp.resolve("server.jar");
        java.nio.file.Files.writeString(jar, "x");
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        // A "jar" that is not a jar: the child dies at once, which must be reported, not waited on.
        Local local = new Local(port, jar, java, "jdbc:postgresql://h:5432/d", "u", "p", "", "", 5, "", "", "", "", tmp.resolve("l.log"));
        AppConfig config = new AppConfig(Mode.LOCAL, null, local, null);
        long start = System.nanoTime();
        assertThatThrownBy(() -> StartupCoordinator.prepare(config, m -> { }))
                .isInstanceOf(LocalServerException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(30));
        assertThat(HealthProbe.check("http://127.0.0.1:" + port, Duration.ofSeconds(1)).up()).isFalse();
        StartupCoordinator.shutdown();
    }
}
