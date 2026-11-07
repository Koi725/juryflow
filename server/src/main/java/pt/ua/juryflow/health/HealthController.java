package pt.ua.juryflow.health;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public liveness check for load balancers and container healthchecks. It reports UP/DOWN and the release version,
 * never hostnames or error details. 503 when the database cannot answer.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbc;
    private final String version;

    public HealthController(JdbcTemplate jdbc, ObjectProvider<BuildProperties> buildProperties) {
        this.jdbc = jdbc;
        BuildProperties build = buildProperties.getIfAvailable();
        this.version = build == null ? "dev" : build.getVersion();
    }

    public record HealthResponse(String status, String database, String version) {
    }

    @GetMapping
    public ResponseEntity<HealthResponse> health() {
        boolean databaseUp = databaseUp();
        HealthResponse body = new HealthResponse(databaseUp ? "UP" : "DOWN", databaseUp ? "UP" : "DOWN", version);
        return ResponseEntity.status(databaseUp ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    private boolean databaseUp() {
        try {
            return Integer.valueOf(1).equals(jdbc.queryForObject("select 1", Integer.class));
        } catch (RuntimeException e) {
            return false;
        }
    }
}
