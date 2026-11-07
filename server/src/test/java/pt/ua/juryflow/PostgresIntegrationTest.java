package pt.ua.juryflow;

import java.util.UUID;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base class for integration tests: full application context on a real PostgreSQL (Testcontainers).
 * One container is started per test run and shared by every integration test class, so tests must use unique data.
 */
@SpringBootTest
public abstract class PostgresIntegrationTest {

    protected static final String ADMIN_USERNAME = "it-admin";
    protected static final String ADMIN_PASSWORD = "it-" + UUID.randomUUID();

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("juryflow.bootstrap.admin.username", () -> ADMIN_USERNAME);
        registry.add("juryflow.bootstrap.admin.password", () -> ADMIN_PASSWORD);
    }
}
