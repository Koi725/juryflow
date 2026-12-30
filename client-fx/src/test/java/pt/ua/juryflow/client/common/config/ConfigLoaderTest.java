package pt.ua.juryflow.client.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.config.AppConfig.Mode;

class ConfigLoaderTest {

    @TempDir
    Path tmp;

    private Path write(Path dir, String content) throws IOException {
        Files.createDirectories(dir);
        Path file = dir.resolve(ConfigLoader.FILE_NAME);
        Files.writeString(file, content);
        return file;
    }

    @Test
    void defaultsAreRemoteLocalhost() {
        AppConfig config = new ConfigLoader(Map.of(), null, tmp.resolve("user")).load(new String[0]);
        assertThat(config.mode()).isEqualTo(Mode.REMOTE);
        assertThat(config.serverUrl()).isEqualTo("http://localhost:8080");
        assertThat(config.effectiveServerUrl()).isEqualTo("http://localhost:8080");
        assertThat(config.source()).isNull();
        assertThat(config.local().port()).isEqualTo(8080);
        assertThat(config.local().startupTimeoutSeconds()).isEqualTo(90);
        assertThat(config.local().logFile()).isEqualTo(tmp.resolve("user/logs/server.log"));
    }

    @Test
    void configArgumentBeatsEverything() throws IOException {
        Path viaArg = write(tmp.resolve("arg"), "mode=remote\nserver.url=http://arg:1/");
        write(tmp.resolve("app/app"), "server.url=http://app:1");
        write(tmp.resolve("user"), "server.url=http://user:1");
        ConfigLoader loader = new ConfigLoader(Map.of("JURYFLOW_CONFIG", write(tmp.resolve("env"), "server.url=http://env:1").toString()),
                tmp.resolve("app"), tmp.resolve("user"));
        AppConfig config = loader.load(new String[] {"--config=" + viaArg});
        assertThat(config.serverUrl()).isEqualTo("http://arg:1");
        assertThat(config.source()).isEqualTo(viaArg);
    }

    @Test
    void lookupOrderEnvThenAppThenUser() throws IOException {
        Path env = write(tmp.resolve("env"), "server.url=http://env:1");
        write(tmp.resolve("app/app"), "server.url=http://app:1");
        write(tmp.resolve("user"), "server.url=http://user:1");
        assertThat(new ConfigLoader(Map.of("JURYFLOW_CONFIG", env.toString()), tmp.resolve("app"), tmp.resolve("user"))
                .load(new String[0]).serverUrl()).isEqualTo("http://env:1");
        assertThat(new ConfigLoader(Map.of(), tmp.resolve("app"), tmp.resolve("user")).load(null).serverUrl()).isEqualTo("http://app:1");
        assertThat(new ConfigLoader(Map.of(), null, tmp.resolve("user")).load(new String[0]).serverUrl()).isEqualTo("http://user:1");
        assertThat(new ConfigLoader(Map.of(), tmp.resolve("other"), tmp.resolve("nouser")).load(new String[0]).serverUrl())
                .isEqualTo("http://localhost:8080");
    }

    @Test
    void missingExplicitFileIsAnError() {
        ConfigLoader loader = new ConfigLoader(Map.of(), null, tmp);
        assertThatThrownBy(() -> loader.load(new String[] {"--config=" + tmp.resolve("nope.properties")}))
                .isInstanceOf(ConfigException.class).hasMessageContaining("--config");
        assertThatThrownBy(() -> new ConfigLoader(Map.of("JURYFLOW_CONFIG", tmp.resolve("nope").toString()), null, tmp).load(new String[0]))
                .isInstanceOf(ConfigException.class).hasMessageContaining("JURYFLOW_CONFIG");
    }

    @Test
    void parsesLocalSettingsAndResolvesRelativePaths() throws IOException {
        Path file = write(tmp.resolve("c"), """
                mode = LOCAL
                local.port=8099
                local.server-jar=server/x.jar
                local.java=C:\\\\tools\\\\java.exe
                local.db.url=jdbc:postgresql://db:5432/jf
                local.db.user=me
                local.db.password=secret
                local.profile=demo
                local.demo-password=demo-pass
                local.startup-timeout-seconds=30
                local.admin.username=root
                local.log-file=/var/log/jf.log
                """);
        ConfigLoader loader = new ConfigLoader(Map.of(), tmp.resolve("inst"), tmp.resolve("user"));
        AppConfig config = loader.load(new String[] {"--config=" + file});
        AppConfig.Local l = config.local();
        assertThat(config.isLocal()).isTrue();
        assertThat(config.effectiveServerUrl()).isEqualTo("http://127.0.0.1:8099");
        assertThat(l.serverJar()).isEqualTo(tmp.resolve("inst/server/x.jar"));
        assertThat(l.javaPath()).isNotNull();
        assertThat(l.dbUrl()).isEqualTo("jdbc:postgresql://db:5432/jf");
        assertThat(l.dbUser()).isEqualTo("me");
        assertThat(l.dbPassword()).isEqualTo("secret");
        assertThat(l.springProfile()).isEqualTo("demo");
        assertThat(l.demoPassword()).isEqualTo("demo-pass");
        assertThat(l.startupTimeoutSeconds()).isEqualTo(30);
        assertThat(l.adminUsername()).isEqualTo("root");
        assertThat(l.logFile()).isEqualTo(Path.of("/var/log/jf.log"));
        assertThat(l.toString()).doesNotContain("secret");
    }

    @Test
    void defaultServerJarIsInsideTheInstalledApp() throws IOException {
        ConfigLoader loader = new ConfigLoader(Map.of(), tmp.resolve("inst"), tmp.resolve("u"));
        assertThat(loader.parse(new Properties(), null).local().serverJar()).isEqualTo(tmp.resolve("inst/server/juryflow-server.jar"));
        Files.createDirectories(tmp.resolve("inst/app/server"));
        Files.writeString(tmp.resolve("inst/app/server/juryflow-server.jar"), "x");
        assertThat(loader.parse(new Properties(), null).local().serverJar()).isEqualTo(tmp.resolve("inst/app/server/juryflow-server.jar"));
    }

    @Test
    void rejectsBadValues() {
        ConfigLoader loader = new ConfigLoader(Map.of(), null, tmp);
        assertThatThrownBy(() -> loader.parse(props("mode", "both"), null)).isInstanceOf(ConfigException.class).hasMessageContaining("mode");
        assertThatThrownBy(() -> loader.parse(props("server.url", "localhost:8080"), null)).hasMessageContaining("server.url");
        assertThatThrownBy(() -> loader.parse(props("local.port", "abc"), null)).hasMessageContaining("local.port");
        assertThatThrownBy(() -> loader.parse(props("local.port", "70000"), null)).hasMessageContaining("between");
    }

    @Test
    void userDirAndAppRoot() {
        assertThat(ConfigLoader.userDir(Map.of("APPDATA", "C:\\Users\\a\\AppData\\Roaming"), "Windows 11", Path.of("/h")).getFileName().toString())
                .endsWith("JuryFlow");
        assertThat(ConfigLoader.userDir(Map.of(), "Windows 11", Path.of("/h"))).isEqualTo(Path.of("/h/.juryflow"));
        assertThat(ConfigLoader.userDir(Map.of("APPDATA", "/x"), "Mac OS X", Path.of("/h"))).isEqualTo(Path.of("/h/.juryflow"));
        assertThat(ConfigLoader.appRoot("/Applications/JuryFlow.app/Contents/MacOS/JuryFlow")).isEqualTo(Path.of("/Applications/JuryFlow.app/Contents"));
        assertThat(ConfigLoader.appRoot("/opt/JuryFlow/JuryFlow")).isEqualTo(Path.of("/opt/JuryFlow"));
        assertThat(ConfigLoader.appRoot(null)).isNull();
    }

    @Test
    void savedRemoteChoiceReplacesModeAndAddressOfTheFoundFile() throws IOException {
        write(tmp.resolve("app/app"), "mode=local\nlocal.port=8099");
        new ConnectionStore(tmp.resolve("user")).save(ConnectionChoice.remote("https://juryflow.example.com/"));
        AppConfig config = new ConfigLoader(Map.of(), tmp.resolve("app"), tmp.resolve("user")).load(new String[0]);
        assertThat(config.mode()).isEqualTo(Mode.REMOTE);
        assertThat(config.effectiveServerUrl()).isEqualTo("https://juryflow.example.com");
        assertThat(config.local().port()).isEqualTo(8099);
        assertThat(config.source()).isEqualTo(tmp.resolve("app/app/" + ConfigLoader.FILE_NAME));
    }

    @Test
    void savedLocalChoiceWorksWithoutAnyConfigFile() {
        new ConnectionStore(tmp.resolve("user")).save(ConnectionChoice.local());
        AppConfig config = new ConfigLoader(Map.of(), null, tmp.resolve("user")).load(null);
        assertThat(config.isLocal()).isTrue();
        assertThat(config.effectiveServerUrl()).isEqualTo("http://127.0.0.1:8080");
    }

    @Test
    void savedChoiceIsIgnoredWhenAFileIsNamedExplicitly() throws IOException {
        new ConnectionStore(tmp.resolve("user")).save(ConnectionChoice.remote("https://saved.example.com"));
        Path viaArg = write(tmp.resolve("arg"), "mode=remote\nserver.url=http://arg:1");
        Path viaEnv = write(tmp.resolve("env"), "mode=local");
        assertThat(new ConfigLoader(Map.of(), null, tmp.resolve("user")).load(new String[] {"--config=" + viaArg}).serverUrl())
                .isEqualTo("http://arg:1");
        assertThat(new ConfigLoader(Map.of("JURYFLOW_CONFIG", viaEnv.toString()), null, tmp.resolve("user"))
                .load(new String[0]).isLocal()).isTrue();
    }

    @Test
    void corruptSavedChoiceFallsBackToTheFile() throws IOException {
        write(tmp.resolve("user"), "server.url=http://user:1");
        Files.writeString(tmp.resolve("user").resolve(ConnectionStore.FILE_NAME), "mode=cloud");
        AppConfig config = new ConfigLoader(Map.of(), null, tmp.resolve("user")).load(new String[0]);
        assertThat(config.serverUrl()).isEqualTo("http://user:1");
        assertThat(config.mode()).isEqualTo(Mode.REMOTE);
    }

    private static Properties props(String k, String v) {
        Properties p = new Properties();
        p.setProperty(k, v);
        return p;
    }
}
