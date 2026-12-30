package pt.ua.juryflow.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

class HealthControllerTest {

    @SuppressWarnings("unchecked")
    private static ObjectProvider<BuildProperties> provider(String version) {
        ObjectProvider<BuildProperties> provider = mock(ObjectProvider.class);
        BuildProperties build = version == null ? null : mock(BuildProperties.class);
        if (build != null) {
            when(build.getVersion()).thenReturn(version);
        }
        when(provider.getIfAvailable()).thenReturn(build);
        return provider;
    }

    @Test
    void versionIsDevWhenNoBuildInfoExists() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("select 1", Integer.class)).thenReturn(1);

        assertThat(new HealthController(jdbc, provider(null)).health().getBody().version()).isEqualTo("dev");
    }

    @Test
    void upWhenTheDatabaseAnswers() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("select 1", Integer.class)).thenReturn(1);

        var response = new HealthController(jdbc, provider("1.2.1")).health();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isEqualTo(new HealthController.HealthResponse("UP", "1.2.1"));
    }

    @Test
    void responseHasExactlyStatusAndVersion() {
        var names = java.util.Arrays.stream(HealthController.HealthResponse.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName)
                .toList();

        assertThat(names).containsExactly("status", "version");
    }

    @Test
    void downWithoutDetailsWhenTheDatabaseFails() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("select 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("connection refused to db:5432"));

        var response = new HealthController(jdbc, provider("1.2.1")).health();

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getBody()).isEqualTo(new HealthController.HealthResponse("DOWN", "1.2.1"));
    }
}
