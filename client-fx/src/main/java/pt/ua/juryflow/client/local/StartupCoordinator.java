package pt.ua.juryflow.client.local;

import java.nio.file.Path;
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
        if (!config.isLocal()) {
            return config.effectiveServerUrl();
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
