package pt.ua.juryflow.client.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.config.AppConfig.Local;
import pt.ua.juryflow.client.support.StubServer;

class LocalServerTest {

    @TempDir
    Path tmp;

    private Local local(int port, int timeout) {
        return new Local(port, tmp.resolve("server.jar"), null, "jdbc:postgresql://h:5432/d", "u", "p", "demo", "dp", timeout,
                "", "", "", "", tmp.resolve("logs/server.log"));
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    private static List<String> dummy(String mode) throws Exception {
        Path classes = Path.of(DummyServer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<String> cmd = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classes.toString(), DummyServer.class.getName()));
        if (mode != null) {
            cmd.add(mode);
        }
        return cmd;
    }

    @Test
    void environmentHasTheServerVariables() {
        Local l = new Local(8095, tmp.resolve("s.jar"), null, "jdbc:x", "usr", "pw", "demo", "dp", 10, "root", "rp", "r@x", "Root", tmp.resolve("l"));
        assertThat(LocalServer.environment(l)).containsEntry("DB_URL", "jdbc:x").containsEntry("DB_USER", "usr")
                .containsEntry("DB_PASSWORD", "pw").containsEntry("SERVER_PORT", "8095").containsEntry("SERVER_ADDRESS", "127.0.0.1")
                .containsEntry("SPRING_PROFILES_ACTIVE", "demo").containsEntry("DEMO_PASSWORD", "dp")
                .containsEntry("ADMIN_USERNAME", "root").containsEntry("ADMIN_PASSWORD", "rp")
                .containsEntry("ADMIN_EMAIL", "r@x").containsEntry("ADMIN_FULL_NAME", "Root");
        assertThat(LocalServer.environment(local(8080, 10))).doesNotContainKeys("ADMIN_USERNAME", "ADMIN_PASSWORD");
    }

    @Test
    void commandLineRunsTheJar() {
        List<String> cmd = LocalServer.commandLine(Path.of("/rt/bin/java"), local(8080, 10));
        assertThat(cmd.get(0)).isEqualTo("/rt/bin/java");
        assertThat(cmd).contains("-jar", tmp.resolve("server.jar").toString());
    }

    @Test
    void resolveJavaPrefersConfiguredThenBundledThenRunningJvm() throws IOException {
        Path root = tmp.resolve("inst");
        String exe = System.getProperty("os.name").toLowerCase().contains("windows") ? "java.exe" : "java";
        Path bundled = Files.createDirectories(root.resolve("runtime/bin")).resolve(exe);
        Files.writeString(bundled, "x");
        assertThat(LocalServer.resolveJava(local(1, 5), root, "/jh")).isEqualTo(bundled);
        assertThat(LocalServer.resolveJava(local(1, 5), tmp.resolve("none"), "/jh")).isEqualTo(Path.of("/jh/bin", exe));
        Local explicit = new Local(1, tmp, Path.of("/my/java"), "", "", "", "", "", 5, "", "", "", "", tmp);
        assertThat(LocalServer.resolveJava(explicit, root, "/jh")).isEqualTo(Path.of("/my/java"));
    }

    @Test
    void doesNotStartASecondServerWhenOneAnswers() throws Exception {
        try (StubServer stub = new StubServer().on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}")) {
            int port = Integer.parseInt(stub.baseUrl().substring(stub.baseUrl().lastIndexOf(':') + 1));
            LocalServer server = new LocalServer(local(port, 5));
            List<String> messages = new ArrayList<>();
            server.start(Path.of("/does/not/exist"), messages::add);
            assertThat(server.ownsProcess()).isFalse();
            assertThat(messages).anyMatch(m -> m.contains("already running"));
            assertThat(stub.requests()).hasSize(1);
            server.stop();
        }
    }

    @Test
    void healthProbeReadsStatusAndVersion() {
        try (StubServer up = new StubServer().on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}");
                StubServer down = new StubServer().on("GET", "/api/health", 503, "{\"status\":\"DOWN\",\"database\":\"DOWN\",\"version\":\"1.2.0\"}")) {
            HealthProbe.Result ok = HealthProbe.check(up.baseUrl(), Duration.ofSeconds(2));
            assertThat(ok.up()).isTrue();
            assertThat(ok.version()).isEqualTo("1.2.0");
            assertThat(HealthProbe.check(down.baseUrl(), Duration.ofSeconds(2)).up()).isFalse();
            assertThat(HealthProbe.check("http://127.0.0.1:1", Duration.ofSeconds(1)).httpStatus()).isEqualTo(-1);
        }
    }

    @Test
    void startsWaitsForHealthAndStopsTheChildProcess() throws Exception {
        int port = freePort();
        LocalServer server = new LocalServer(local(port, 30));
        server.useCommand(dummy(null));
        try {
            server.start(Path.of("ignored"), m -> { });
            assertThat(server.ownsProcess()).isTrue();
            assertThat(HealthProbe.check(server.baseUrl(), Duration.ofSeconds(2)).version()).isEqualTo("9.9.9");
            assertThat(Files.readString(tmp.resolve("logs/server.log"))).contains("dummy server up on " + port)
                    .contains("db=jdbc:postgresql://h:5432/d");
        } finally {
            server.stop();
        }
        assertThat(server.ownsProcess()).isFalse();
        assertThat(HealthProbe.check(server.baseUrl(), Duration.ofSeconds(1)).up()).isFalse();
        server.stop();
    }

    @Test
    void reportsPostgresProblemWhenTheServerDiesAtStartup() throws Exception {
        LocalServer server = new LocalServer(local(freePort(), 30));
        server.useCommand(dummy("die"));
        assertThatThrownBy(() -> server.start(Path.of("ignored"), m -> { }))
                .isInstanceOf(LocalServerException.class)
                .hasMessageContaining("exit code 3")
                .hasMessageContaining("PostgreSQL is not reachable")
                .hasMessageContaining("server.log");
    }

    @Test
    void timesOutAndKillsAServerThatNeverAnswers() throws Exception {
        LocalServer server = new LocalServer(local(freePort(), 5));
        server.useCommand(dummy("silent"));
        long start = System.nanoTime();
        assertThatThrownBy(() -> server.start(Path.of("ignored"), m -> { }))
                .isInstanceOf(LocalServerException.class).hasMessageContaining("did not answer within 5 seconds");
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(30));
        assertThat(server.ownsProcess()).isFalse();
    }

    @Test
    void missingJarGivesAClearError() {
        LocalServer server = new LocalServer(local(1, 5));
        assertThatThrownBy(() -> server.start(Path.of("/bin/sh"), m -> { }))
                .isInstanceOf(LocalServerException.class).hasMessageContaining("server file was not found");
    }

    @Test
    void explainRecognisesCommonCauses() {
        Path log = Path.of("server.log");
        assertThat(LocalServer.explain("h", "FATAL: password authentication failed for user \"x\"", log)).contains("rejected the user or password");
        assertThat(LocalServer.explain("h", "FATAL: database \"juryflow\" does not exist", log)).contains("does not exist");
        assertThat(LocalServer.explain("h", "Web server failed to start. Port 8080 was already in use.", log)).contains("local.port");
        assertThat(Map.of("k", LocalServer.explain("h", "", log))).containsValue("h\nLog file: server.log");
    }
}
