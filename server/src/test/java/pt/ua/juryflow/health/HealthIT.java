package pt.ua.juryflow.health;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import pt.ua.juryflow.ApiIntegrationTest;

class HealthIT extends ApiIntegrationTest {

    @Test
    void healthIsPublicAndReportsOnlyStatusAndDatabase() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"))
                .andExpect(jsonPath("$.version").value("1.2.1"))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void healthDoesNotAcceptWrites() throws Exception {
        mvc.perform(post("/api/health")).andExpect(status().isUnauthorized());
    }

    @Test
    void noActuatorEndpointIsExposed() throws Exception {
        mvc.perform(get("/actuator")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env").with(as(adminToken()))).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health").with(as(adminToken()))).andExpect(status().isNotFound());
    }
}
