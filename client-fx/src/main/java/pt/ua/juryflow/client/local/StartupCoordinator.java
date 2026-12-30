package pt.ua.juryflow.client.local;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;
import pt.ua.juryflow.client.common.config.AppConfig;
import pt.ua.juryflow.client.common.config.ConfigLoader;

/**
 * What the app calls at start and exit.
 * <pre>
 * AppConfig config = ConfigLoader.forThisProcess().load(args);
 * String url = StartupCoordinator.prepare(config, progress);   // blocking: run in a background task
 * ...                                                         // build ApiClient(url, ...)
 * StartupCoordinator.shutdown();                              // in Application.stop()
 * </pre>
 */
public final class StartupCoordinator {

    private static final Duration REMOTE_WAIT = Duration.ofSeconds(20);
    private static final Duration PROBE = Duration.ofSeconds(5);
    private static final Duration RETRY_PAUSE = Duration.ofMillis(500);

    private static LocalServer server;
    private static Thread hook;

    private StartupCoordinator() {
    }

    /**
     * LOCAL: starts the server (unless one already answers) and returns its URL.
     * REMOTE: checks nothing and returns the configured URL.
     *
     * @throws LocalServerException with a user-readable message
     */
    public static synchronized String prepare(AppConfig config, Consumer<String> progress) {
        return prepare(config, progress, REMOTE_WAIT);
    }

    /**
     * Like {@link #prepare(AppConfig, Consumer)} with a chosen bound for REMOTE mode. LOCAL mode is bounded by
     * {@code local.startup-timeout-seconds}. REMOTE waits at most {@code remoteWait} for the address to answer at all
     * (any HTTP answer ends the wait; the login screen deals with the rest).
     */
    static synchronized String prepare(AppConfig config, Consumer<String> progress, Duration remoteWait) {
        if (!config.isLocal()) {
            return waitForRemote(config.effectiveServerUrl(), progress, remoteWait);
        }
        shutdown();
        LocalServer candidate = new LocalServer(config.local());
        Path appRoot = ConfigLoader.appRoot(System.getProperty("jpackage.app-path"));
        Path java = LocalServer.resolveJava(config.local(), appRoot, System.getProperty("java.home"));
        server = candidate;
        // Also stop the server when the JVM dies without Application.stop().
        hook = new Thread(candidate::stop, "juryflow-stop-server");
        Runtime.getRuntime().addShutdownHook(hook);
        try {
            candidate.start(java, progress);
        } catch (RuntimeException e) {
            shutdown();
            throw e;
        }
        return candidate.baseUrl();
    }

    private static String waitForRemote(String url, Consumer<String> progress, Duration wait) {
        Instant deadline = Instant.now().plus(wait);
        HealthProbe.Result last;
        while (true) {
            Duration left = Duration.between(Instant.now(), deadline);
            if (left.isNegative() || left.isZero()) {
                left = Duration.ofMillis(200);
            }
            progress.accept("Connecting to the server...");
            last = HealthProbe.check(url, left.compareTo(PROBE) > 0 ? PROBE : left);
            if (last.httpStatus() != -1) {
                return url;
            }
            if (!Instant.now().plus(RETRY_PAUSE).isBefore(deadline)) {
                break;
            }
            try {
                Thread.sleep(RETRY_PAUSE.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LocalServerException("Interrupted while connecting", StartupProblem.Kind.SERVER_DOWN);
            }
        }
        StartupProblem.Kind kind = StartupProblem.fromProbe(last.body());
        throw new LocalServerException("No answer from " + url + " (" + last.body() + ")", kind);
    }

    /** Stops the server that {@link #prepare} started (no-op in REMOTE mode or when it was already running). */
    public static synchronized void shutdown() {
        if (server != null) {
            server.stop();
            server = null;
        }
        if (hook != null) {
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (IllegalStateException ignored) {
                // JVM is already shutting down
            }
            hook = null;
        }
    }

}
