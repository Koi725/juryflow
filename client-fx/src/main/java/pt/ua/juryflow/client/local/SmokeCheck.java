package pt.ua.juryflow.client.local;

import java.io.PrintStream;
import java.time.Duration;
import pt.ua.juryflow.client.common.config.AppConfig;
import pt.ua.juryflow.client.common.config.ConfigException;
import pt.ua.juryflow.client.common.config.ConfigLoader;

/** {@code --smoke}: loads the config, makes sure the server answers /api/health and reports UP (exit 0) or not (exit 1). */
public final class SmokeCheck {

    private SmokeCheck() {
    }

    public static int run(String[] args) {
        return run(args, ConfigLoader.forThisProcess(), System.out);
    }

    static int run(String[] args, ConfigLoader loader, PrintStream out) {
        try {
            AppConfig config = loader.load(args);
            out.println("SMOKE config: mode=" + config.mode() + " file=" + (config.source() == null ? "(defaults)" : config.source()));
            String url;
            try {
                url = StartupCoordinator.prepare(config, message -> out.println("SMOKE " + message));
            } catch (LocalServerException e) {
                out.println("SMOKE FAILED: " + e.getMessage());
                return 1;
            }
            HealthProbe.Result health = HealthProbe.check(url, Duration.ofSeconds(10));
            if (health.up()) {
                out.println("SMOKE OK: " + url + "/api/health -> UP version=" + health.version());
                return 0;
            }
            out.println("SMOKE FAILED: " + url + "/api/health -> HTTP " + health.httpStatus() + " " + health.body());
            return 1;
        } catch (ConfigException e) {
            out.println("SMOKE FAILED: " + e.getMessage());
            return 1;
        } finally {
            StartupCoordinator.shutdown();
        }
    }
}
