package pt.ua.juryflow.client.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.config.ConfigLoader;
import pt.ua.juryflow.client.support.StubServer;

class SmokeCheckTest {

    @TempDir
    Path tmp;

    private int run(String url, ByteArrayOutputStream buffer) throws Exception {
        Path file = tmp.resolve("juryflow.properties");
        Files.writeString(file, "mode=remote\nserver.url=" + url + "\n");
        return SmokeCheck.run(new String[] {"--smoke", "--config=" + file}, new ConfigLoader(Map.of(), null, tmp),
                new PrintStream(buffer, true));
    }

    @Test
    void remoteUpIsExitZero() throws Exception {
        try (StubServer stub = new StubServer().on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            assertThat(run(stub.baseUrl(), out)).isZero();
            assertThat(out.toString()).contains("SMOKE OK").contains("version=1.2.0");
        }
    }

    @Test
    void remoteDownIsExitOne() throws Exception {
        try (StubServer stub = new StubServer().on("GET", "/api/health", 503, "{\"status\":\"DOWN\",\"database\":\"DOWN\",\"version\":\"1.2.0\"}")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            assertThat(run(stub.baseUrl(), out)).isEqualTo(1);
            assertThat(out.toString()).contains("SMOKE FAILED").contains("503");
        }
    }

    @Test
    void badConfigIsExitOne() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int code = SmokeCheck.run(new String[] {"--config=" + tmp.resolve("missing")}, new ConfigLoader(Map.of(), null, tmp),
                new PrintStream(out, true));
        assertThat(code).isEqualTo(1);
        assertThat(out.toString()).contains("SMOKE FAILED").contains("does not exist");
    }

    @Test
    void localModeWithoutServerFileFailsClearly() throws Exception {
        Path file = tmp.resolve("local.properties");
        Files.writeString(file, "mode=local\nlocal.port=1\nlocal.server-jar=" + tmp.resolve("nope.jar").toString().replace("\\", "\\\\") + "\n");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertThat(SmokeCheck.run(new String[] {"--config=" + file}, new ConfigLoader(Map.of(), null, tmp), new PrintStream(out, true))).isEqualTo(1);
        assertThat(out.toString()).contains("server file was not found");
    }
}
