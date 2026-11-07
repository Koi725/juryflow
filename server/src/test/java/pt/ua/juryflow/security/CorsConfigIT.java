package pt.ua.juryflow.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import pt.ua.juryflow.ApiIntegrationTest;

/** Own context: the allowed origins come from configuration (the CORS_ALLOWED_ORIGINS variable). */
@SpringBootTest(properties = "juryflow.cors.allowed-origins=https://app.example, https://admin.example")
class CorsConfigIT extends ApiIntegrationTest {

    private void preflight(String origin, boolean allowed) throws Exception {
        var result = mvc.perform(options("/api/projects")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"));
        if (allowed) {
            result.andExpect(status().isOk()).andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin));
        } else {
            result.andExpect(status().isForbidden());
        }
    }

    @Test
    void onlyTheConfiguredOriginsAreAllowed() throws Exception {
        preflight("https://app.example", true);
        preflight("https://admin.example", true);
        preflight("app://juryflow", false);
        preflight("http://localhost:3000", false);
    }
}
