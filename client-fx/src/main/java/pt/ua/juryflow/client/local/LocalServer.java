package pt.ua.juryflow.client.local;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import pt.ua.juryflow.client.common.config.AppConfig.Local;

/** Runs the bundled server JAR as a child process and waits for /api/health. No JavaFX. */
public final class LocalServer {

    private static final Duration POLL = Duration.ofMillis(500);

    private final Local config;
    private Process process;
    private List<String> commandOverride; // tests only

    public LocalServer(Local config) {
        this.config = config;
    }

    /** Tests only: run this command instead of {@code java -jar}. */
    void useCommand(List<String> command) {
        this.commandOverride = command;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + config.port();
    }

    /** True when this object started the process (false: a server was already answering and is left alone). */
    public boolean ownsProcess() {
        return process != null;
    }

    /** The java executable: configured, else the bundled runtime next to the launcher, else the running JVM. */
    public static Path resolveJava(Local config, Path appRoot, String javaHome) {
        if (config.javaPath() != null) {
            return config.javaPath();
        }
        String exe = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows") ? "java.exe" : "java";
        if (appRoot != null) {
            for (Path candidate : new Path[] {
                    appRoot.resolve("runtime").resolve("bin").resolve(exe),
                    appRoot.resolve("runtime").resolve("Contents").resolve("Home").resolve("bin").resolve(exe)}) {
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return Path.of(javaHome).resolve("bin").resolve(exe);
    }

    public static List<String> commandLine(Path java, Local config) {
        return List.of(java.toString(), "-Xmx512m", "-jar", config.serverJar().toString());
    }

    /** Environment the server reads (application.yml). Blank optional values are left out. */
    public static Map<String, String> environment(Local c) {
        Map<String, String> env = new LinkedHashMap<>();
        env.put("DB_URL", c.dbUrl());
        env.put("DB_USER", c.dbUser());
        env.put("DB_PASSWORD", c.dbPassword());
        env.put("SERVER_PORT", String.valueOf(c.port()));
        env.put("SERVER_ADDRESS", "127.0.0.1");
        putIfSet(env, "SPRING_PROFILES_ACTIVE", c.springProfile());
        putIfSet(env, "DEMO_PASSWORD", c.demoPassword());
        putIfSet(env, "ADMIN_USERNAME", c.adminUsername());
        putIfSet(env, "ADMIN_PASSWORD", c.adminPassword());
        putIfSet(env, "ADMIN_EMAIL", c.adminEmail());
        putIfSet(env, "ADMIN_FULL_NAME", c.adminFullName());
        return env;
    }

    private static void putIfSet(Map<String, String> env, String key, String value) {
        if (value != null && !value.isBlank()) {
            env.put(key, value);
        }
    }

    /** Starts the server unless one already answers; returns when /api/health is UP. */
    public void start(Path java, Consumer<String> progress) {
        if (HealthProbe.check(baseUrl(), Duration.ofSeconds(2)).up()) {
            progress.accept("A server is already running on port " + config.port());
            return;
        }
        if (commandOverride == null && !Files.isRegularFile(config.serverJar())) {
            throw new LocalServerException("The server file was not found: " + config.serverJar()
                    + "\nCheck local.server-jar in juryflow.properties, or reinstall JuryFlow.", StartupProblem.Kind.SETTINGS);
        }
        if (commandOverride == null && !Files.isRegularFile(java)) {
            throw new LocalServerException("Java was not found: " + java + "\nCheck local.java in juryflow.properties.",
                    StartupProblem.Kind.SETTINGS);
        }
        Path log = config.logFile();
        long logStart;
        try {
            Files.createDirectories(log.toAbsolutePath().getParent());
            logStart = Files.exists(log) ? Files.size(log) : 0;
            Files.writeString(log, System.lineSeparator() + "=== JuryFlow starting server " + Instant.now() + " ===" + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new LocalServerException("Cannot write the server log " + log + ": " + e.getMessage(), e);
        }
        ProcessBuilder builder = new ProcessBuilder(commandOverride != null ? commandOverride : commandLine(java, config))
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
        builder.environment().putAll(environment(config));
        progress.accept("Starting the JuryFlow server...");
        try {
            process = builder.start();
        } catch (IOException e) {
            throw new LocalServerException("Cannot start the server: " + e.getMessage(), e);
        }
        waitUntilUp(log, logStart, progress);
    }

    private void waitUntilUp(Path log, long logStart, Consumer<String> progress) {
        Instant deadline = Instant.now().plusSeconds(config.startupTimeoutSeconds());
        while (Instant.now().isBefore(deadline)) {
            if (!process.isAlive()) {
                String tail = tail(log, logStart);
                int code = exitCode();
                stop();
                throw new LocalServerException(explain("The server stopped during startup (exit code "
                        + code + ").", tail, log), kindOf(tail, StartupProblem.Kind.SERVER_DOWN));
            }
            if (HealthProbe.check(baseUrl(), Duration.ofSeconds(2)).up()) {
                progress.accept("Server is up");
                return;
            }
            progress.accept("Waiting for the server...");
            try {
                Thread.sleep(POLL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stop();
                throw new LocalServerException("Interrupted while waiting for the server", StartupProblem.Kind.SERVER_DOWN);
            }
        }
        String tail = tail(log, logStart);
        stop();
        throw new LocalServerException(explain("The server did not answer within " + config.startupTimeoutSeconds() + " seconds.", tail, log),
                kindOf(tail, StartupProblem.Kind.TIMEOUT));
    }

    private static StartupProblem.Kind kindOf(String tail, StartupProblem.Kind otherwise) {
        StartupProblem.Kind fromLog = StartupProblem.fromLog(tail);
        return fromLog != null ? fromLog : otherwise;
    }

    private int exitCode() {
        try {
            return process.exitValue();
        } catch (IllegalThreadStateException e) {
            return -1;
        }
    }

    /** Builds the user message; recognises the common PostgreSQL problems in the log tail. */
    static String explain(String headline, String tail, Path log) {
        String lower = tail.toLowerCase(Locale.ROOT);
        String hint = "";
        if (lower.contains("connection refused") || lower.contains("connection to") && lower.contains("refused")
                || lower.contains("the connection attempt failed") || lower.contains("unknownhostexception")) {
            hint = "PostgreSQL is not reachable. Start PostgreSQL and check local.db.url in juryflow.properties.";
        } else if (lower.contains("password authentication failed")) {
            hint = "PostgreSQL rejected the user or password. Check local.db.user and local.db.password.";
        } else if (lower.contains("database \"") && lower.contains("does not exist")) {
            hint = "The PostgreSQL database does not exist. Create it (see docs/deployment.md, \"Without Docker\").";
        } else if (lower.contains("address already in use") || lower.contains("port") && lower.contains("already in use")) {
            hint = "The port is already used by another program. Change local.port in juryflow.properties.";
        }
        StringBuilder message = new StringBuilder(headline);
        if (!hint.isEmpty()) {
            message.append('\n').append(hint);
        }
        message.append("\nLog file: ").append(log);
        List<String> lines = tail.lines().toList();
        List<String> causes = lines.stream().filter(l -> l.startsWith("Caused by:")).toList();
        List<String> shown = causes.isEmpty() ? lines.subList(Math.max(0, lines.size() - 12), lines.size())
                : causes.subList(Math.max(0, causes.size() - 3), causes.size());
        if (!shown.isEmpty()) {
            message.append(causes.isEmpty() ? "\nLast log lines:\n" : "\nCause:\n").append(String.join("\n", shown));
        }
        return message.toString();
    }

    /** Last 60 lines the server wrote since {@code fromOffset} (this start only). */
    static String tail(Path log, long fromOffset) {
        try {
            byte[] all = Files.readAllBytes(log);
            int from = (int) Math.min(fromOffset, all.length);
            String text = new String(all, from, all.length - from, StandardCharsets.UTF_8);
            List<String> lines = new ArrayList<>(text.lines().filter(l -> !l.isBlank()).toList());
            return String.join("\n", lines.subList(Math.max(0, lines.size() - 60), lines.size()));
        } catch (IOException e) {
            return "";
        }
    }

    /** Stops the server this object started (the process and its children). Safe to call twice. */
    public void stop() {
        Process p = process;
        if (p == null) {
            return;
        }
        process = null;
        p.descendants().forEach(ProcessHandle::destroy);
        p.destroy();
        try {
            if (!p.waitFor(10, TimeUnit.SECONDS)) {
                p.descendants().forEach(ProcessHandle::destroyForcibly);
                p.destroyForcibly();
                p.waitFor(5, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            p.destroyForcibly();
        }
    }
}
