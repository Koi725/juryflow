package pt.ua.juryflow.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.ApiIntegrationTest;

class AdminProfessorIT extends ApiIntegrationTest {

    private static String professor(String username, boolean admin) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + USER_PASSWORD + "\",\"fullName\":\"Pro Fessor\","
                + "\"email\":\"p@example.com\",\"admin\":" + admin + "}";
    }

    private long createProfessor(String adminToken, String username, boolean admin) throws Exception {
        String body = mvc.perform(post("/api/users/professors").with(as(adminToken)).contentType(MediaType.APPLICATION_JSON)
                        .content(professor(username, admin)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void anAdminCreatesProfessorsWithOrWithoutAdminRights() throws Exception {
        String admin = adminToken();
        String id = unique();

        mvc.perform(post("/api/users/professors").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(professor("plain-" + id, false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("PROFESSOR"))
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.studentNumber").doesNotExist());
        mvc.perform(post("/api/users/professors").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(professor("boss-" + id, true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.admin").value(true));
        mvc.perform(post("/api/users/professors").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(professor("plain-" + id, false)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/users/professors").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"a\",\"password\":\"x\",\"fullName\":\"\",\"email\":\"no\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(4));
    }

    @Test
    void adminRightsCanBeGrantedAndRemovedFromProfessorsOnly() throws Exception {
        String admin = adminToken();
        String id = unique();
        long professor = createProfessor(admin, "toggle-" + id, false);

        mvc.perform(put("/api/users/" + professor + "/admin").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"admin\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(true));
        // the new administrator really is one
        String token = login("toggle-" + id, USER_PASSWORD);
        mvc.perform(post("/api/me/password").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + USER_PASSWORD + "\",\"newPassword\":\"Another-passw0rd\"}"));
        mvc.perform(get("/api/users").with(as(login("toggle-" + id, "Another-passw0rd")))).andExpect(status().isOk());

        mvc.perform(put("/api/users/" + professor + "/admin").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"admin\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(false));

        long student = newStudent().getId();
        mvc.perform(put("/api/users/" + student + "/admin").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"admin\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/999999/admin").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"admin\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/users/" + professor + "/admin").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anAdminCannotRemoveTheirOwnRights() throws Exception {
        String admin = adminToken();
        long self = userRepository.findByUsername(ADMIN_USERNAME).orElseThrow().getId();

        mvc.perform(put("/api/users/" + self + "/admin").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"admin\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void professorAdminEndpointsAreAdminOnly() throws Exception {
        assertAdminOnly(token -> post("/api/users/professors").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                .content(professor("authz-prof", false)));
        assertAdminOnly(token -> put("/api/users/1/admin").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"admin\":true}"));
    }

    @Test
    void anyProfessorCanListProfessorsButStudentsCannot() throws Exception {
        String professor = professorToken();

        mvc.perform(get("/api/professors").with(as(professor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("PROFESSOR"));
        mvc.perform(get("/api/professors").with(as(studentToken()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/professors")).andExpect(status().isUnauthorized());
    }
}
