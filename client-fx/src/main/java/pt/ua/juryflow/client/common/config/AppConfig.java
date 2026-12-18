package pt.ua.juryflow.client.common.config;

import java.nio.file.Path;

/**
 * Client configuration (see {@link ConfigLoader}). In LOCAL mode the app starts the bundled server itself and talks
 * to it on {@code local.port}; in REMOTE mode it talks to {@code serverUrl}.
 */
public record AppConfig(Mode mode, String serverUrl, Local local, Path source) {

    public enum Mode { LOCAL, REMOTE }

    /** Settings used only in LOCAL mode. Paths are absolute. {@code javaPath} null: pick the bundled runtime. */
    public record Local(
            int port,
            Path serverJar,
            Path javaPath,
            String dbUrl,
            String dbUser,
            String dbPassword,
            String springProfile,
            String demoPassword,
            int startupTimeoutSeconds,
            String adminUsername,
            String adminPassword,
            String adminEmail,
            String adminFullName,
            Path logFile) {

        @Override
        public String toString() {
            return "Local[port=" + port + ", serverJar=" + serverJar + ", javaPath=" + javaPath + ", dbUrl=" + dbUrl
                    + ", dbUser=" + dbUser + ", dbPassword=***, springProfile=" + springProfile
                    + ", startupTimeoutSeconds=" + startupTimeoutSeconds + ", logFile=" + logFile + "]";
        }
    }

    public boolean isLocal() {
        return mode == Mode.LOCAL;
    }

    /** Base URL the client must use: the local server's address in LOCAL mode. */
    public String effectiveServerUrl() {
        return isLocal() ? "http://127.0.0.1:" + local.port() : serverUrl;
    }
}
