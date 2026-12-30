package pt.ua.juryflow.client.common.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import pt.ua.juryflow.client.common.config.AppConfig.Local;
import pt.ua.juryflow.client.common.config.AppConfig.Mode;

/**
 * Finds and parses {@code juryflow.properties}. The first file that exists wins (no merging):
 * <ol>
 *   <li>{@code --config=<path>} argument (must exist)</li>
 *   <li>environment variable {@code JURYFLOW_CONFIG} (must exist)</li>
 *   <li>next to the installed app (the {@code app} folder of the jpackage image, or its root)</li>
 *   <li>{@code %APPDATA%\JuryFlow\juryflow.properties} ({@code ~/.juryflow/juryflow.properties} on other systems)</li>
 *   <li>built-in defaults: REMOTE, http://localhost:8080</li>
 * </ol>
 * Unless step 1 or 2 named the file, the connection the user chose ({@link ConnectionStore}) then replaces
 * {@code mode} and {@code server.url}.
 * Keys are documented in {@code client-fx/packaging/juryflow.properties}.
 */
public final class ConfigLoader {

    public static final String FILE_NAME = "juryflow.properties";
    public static final String DEFAULT_URL = "http://localhost:8080";

    private final Map<String, String> env;
    private final Path appRoot;
    private final Path userDir;

    /**
     * @param appRoot installation root (contains {@code app/} and {@code runtime/}); null when running from an IDE or Maven
     * @param userDir per-user folder (config, logs)
     */
    public ConfigLoader(Map<String, String> env, Path appRoot, Path userDir) {
        this.env = env;
        this.appRoot = appRoot;
        this.userDir = userDir;
    }

    public static ConfigLoader forThisProcess() {
        return new ConfigLoader(System.getenv(), appRoot(System.getProperty("jpackage.app-path")),
                userDir(System.getenv(), System.getProperty("os.name", ""), Path.of(System.getProperty("user.home"))));
    }

    /** Installation root from the launcher path ({@code jpackage.app-path}); handles the macOS {@code Contents/MacOS} layout. */
    public static Path appRoot(String jpackageAppPath) {
        if (jpackageAppPath == null || jpackageAppPath.isBlank()) {
            return null;
        }
        Path parent = Path.of(jpackageAppPath).toAbsolutePath().getParent();
        if (parent != null && parent.getFileName() != null && parent.getFileName().toString().equals("MacOS")) {
            parent = parent.getParent();
        }
        return parent;
    }

    public static Path userDir(Map<String, String> env, String osName, Path home) {
        String appData = env.get("APPDATA");
        if (osName.toLowerCase(Locale.ROOT).contains("windows") && appData != null && !appData.isBlank()) {
            return Path.of(appData).resolve("JuryFlow");
        }
        return home.resolve(".juryflow");
    }

    public Path userDir() {
        return userDir;
    }

    /** The file that {@link #load} would read, or null when the defaults apply. */
    public Path locate(String[] args) {
        for (String arg : args == null ? new String[0] : args) {
            if (arg.startsWith("--config=")) {
                return mustExist(Path.of(arg.substring("--config=".length())), "--config");
            }
        }
        String fromEnv = env.get("JURYFLOW_CONFIG");
        if (fromEnv != null && !fromEnv.isBlank()) {
            return mustExist(Path.of(fromEnv), "JURYFLOW_CONFIG");
        }
        if (appRoot != null) {
            for (Path dir : new Path[] {appRoot.resolve("app"), appRoot}) {
                if (Files.isRegularFile(dir.resolve(FILE_NAME))) {
                    return dir.resolve(FILE_NAME);
                }
            }
        }
        Path user = userDir.resolve(FILE_NAME);
        return Files.isRegularFile(user) ? user : null;
    }

    public AppConfig load(String[] args) {
        Path file = locate(args);
        Properties props = new Properties();
        if (file != null) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                props.load(in);
            } catch (IOException e) {
                throw new ConfigException("Cannot read " + file + ": " + e.getMessage(), e);
            }
        }
        AppConfig config = parse(props, file);
        if (isExplicit(args)) {
            return config;
        }
        return new ConnectionStore(userDir).load().map(choice -> withChoice(config, choice)).orElse(config);
    }

    /** True when {@code --config} or {@code JURYFLOW_CONFIG} names the file: then the saved connection choice is ignored. */
    private boolean isExplicit(String[] args) {
        for (String arg : args == null ? new String[0] : args) {
            if (arg.startsWith("--config=")) {
                return true;
            }
        }
        String fromEnv = env.get("JURYFLOW_CONFIG");
        return fromEnv != null && !fromEnv.isBlank();
    }

    /** The saved choice decides mode and address; every other setting stays as the file says. */
    private static AppConfig withChoice(AppConfig config, ConnectionChoice choice) {
        String url = choice.mode() == Mode.REMOTE ? choice.serverUrl() : config.serverUrl();
        return new AppConfig(choice.mode(), url, config.local(), config.source());
    }

    /** Parses already loaded properties; {@code source} (may be null) is only recorded. */
    public AppConfig parse(Properties props, Path source) {
        Mode mode = switch (text(props, "mode", "remote").toLowerCase(Locale.ROOT)) {
            case "local" -> Mode.LOCAL;
            case "remote" -> Mode.REMOTE;
            default -> throw new ConfigException("mode must be 'local' or 'remote', not '" + text(props, "mode", "") + "'");
        };
        String url = text(props, "server.url", DEFAULT_URL);
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new ConfigException("server.url must start with http:// or https://, not '" + url + "'");
        }
        int port = number(props, "local.port", 8080, 1, 65535);
        int timeout = number(props, "local.startup-timeout-seconds", 90, 5, 3600);
        String jarText = text(props, "local.server-jar", "server/juryflow-server.jar");
        Path jar = Path.of(jarText).isAbsolute() ? Path.of(jarText) : inApp(jarText);
        String javaText = text(props, "local.java", "");
        Path java = javaText.isEmpty() ? null : Path.of(javaText).isAbsolute() ? Path.of(javaText) : inApp(javaText);
        Path log = path(props, "local.log-file", userDir.resolve("logs").resolve("server.log"));
        Local local = new Local(port, jar, java,
                text(props, "local.db.url", "jdbc:postgresql://localhost:5432/juryflow"),
                text(props, "local.db.user", "juryflow"),
                text(props, "local.db.password", ""),
                text(props, "local.profile", ""),
                text(props, "local.demo-password", ""),
                timeout,
                text(props, "local.admin.username", ""),
                text(props, "local.admin.password", ""),
                text(props, "local.admin.email", ""),
                text(props, "local.admin.full-name", ""),
                log);
        return new AppConfig(mode, url, local, source);
    }

    private static Path mustExist(Path path, String origin) {
        if (!Files.isRegularFile(path)) {
            throw new ConfigException("Configuration file given by " + origin + " does not exist: " + path);
        }
        return path;
    }

    private static String text(Properties props, String key, String fallback) {
        String value = props.getProperty(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static int number(Properties props, String key, int fallback, int min, int max) {
        String value = text(props, key, null);
        if (value == null) {
            return fallback;
        }
        try {
            int n = Integer.parseInt(value);
            if (n < min || n > max) {
                throw new ConfigException(key + " must be between " + min + " and " + max + ", not " + n);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new ConfigException(key + " must be a number, not '" + value + "'");
        }
    }

    private static Path path(Properties props, String key, Path fallback) {
        String value = text(props, key, null);
        return value == null ? fallback : Path.of(value).toAbsolutePath();
    }

    /**
     * A path relative to the installation. jpackage puts extra content in the installation root on Windows and in
     * {@code app/} on the macOS dry run, so both are tried; the root is the answer when neither has the file.
     */
    private Path inApp(String relative) {
        Path cwd = Path.of("").toAbsolutePath();
        if (appRoot == null) {
            return cwd.resolve(relative).normalize();
        }
        for (Path base : new Path[] {appRoot, appRoot.resolve("app")}) {
            if (Files.exists(base.resolve(relative))) {
                return base.resolve(relative).normalize();
            }
        }
        return appRoot.resolve(relative).normalize();
    }
}
