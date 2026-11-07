package pt.ua.juryflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.ApiIntegrationTest;

class UserAdminIT extends ApiIntegrationTest {

    private static String student(String username, String password, String email, String number) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"fullName\":\"Ana Silva\","
                + "\"email\":\"" + email + "\",\"studentNumber\":\"" + number + "\"}";
    }

    private long register(String admin, String username, String number) throws Exception {
        String body = mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(student(username, USER_PASSWORD, username + "@example.com", number)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void adminRegistersAStudentWhoCanThenLogIn() throws Exception {
        String admin = adminToken();
        String id = unique();

        mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(student("reg-" + id, USER_PASSWORD, "reg@example.com", "R" + id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("reg-" + id))
                .andExpect(jsonPath("$.studentNumber").value("R" + id))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        assertThat(login("reg-" + id, USER_PASSWORD)).isNotBlank();
        User saved = userRepository.findByUsername("reg-" + id).orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo(USER_PASSWORD);
    }

    @Test
    void duplicateUsernameOrStudentNumberIsAConflict() throws Exception {
        String admin = adminToken();
        String id = unique();
        register(admin, "dup-" + id, "D" + id);

        mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(student("dup-" + id, USER_PASSWORD, "x@example.com", "other" + id)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(student("other-" + id, USER_PASSWORD, "x@example.com", "D" + id)))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        String admin = adminToken();
        mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(student("a b", "short", "not-an-email", "12 34")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(4));
    }

    @Test
    void listFiltersByRoleActiveFlagAndText() throws Exception {
        String admin = adminToken();
        String id = unique();
        long active = register(admin, "flt-a-" + id, "FA" + id);
        long inactive = register(admin, "flt-b-" + id, "FB" + id);
        mvc.perform(post("/api/users/" + inactive + "/deactivate").with(as(admin))).andExpect(status().isOk());

        mvc.perform(get("/api/users").with(as(admin)).param("q", "flt-a-" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(active));
        mvc.perform(get("/api/users").with(as(admin)).param("q", id).param("active", "false"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(inactive))
                .andExpect(jsonPath("$.items[0].active").value(false));
        mvc.perform(get("/api/users").with(as(admin)).param("q", id).param("role", "PROFESSOR"))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/users").with(as(admin)).param("q", "FB" + id.toUpperCase()))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/users").with(as(admin)).param("q", id).param("size", "1").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void likeWildcardsInTheSearchTextAreTreatedLiterally() throws Exception {
        mvc.perform(get("/api/users").with(as(adminToken())).param("q", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void badListParametersAreRejected() throws Exception {
        String admin = adminToken();
        mvc.perform(get("/api/users").with(as(admin)).param("size", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/users").with(as(admin)).param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/users").with(as(admin)).param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/users").with(as(admin)).param("role", "DEAN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deactivatedUserCannotLogInUntilReactivated() throws Exception {
        String admin = adminToken();
        String id = unique();
        long userId = register(admin, "toggle-" + id, "T" + id);
        String token = login("toggle-" + id, USER_PASSWORD);

        mvc.perform(post("/api/users/" + userId + "/deactivate").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/me").with(as(token))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"toggle-" + id + "\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/users/" + userId + "/reactivate").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        assertThat(login("toggle-" + id, USER_PASSWORD)).isNotBlank();
    }

    @Test
    void adminCannotDeactivateThemselves() throws Exception {
        String admin = adminToken();
        long adminId = userRepository.findByUsername(ADMIN_USERNAME).orElseThrow().getId();

        mvc.perform(post("/api/users/" + adminId + "/deactivate").with(as(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownUserIsNotFound() throws Exception {
        String admin = adminToken();
        mvc.perform(get("/api/users/999999").with(as(admin))).andExpect(status().isNotFound());
        mvc.perform(post("/api/users/999999/deactivate").with(as(admin))).andExpect(status().isNotFound());
        mvc.perform(post("/api/users/999999/reactivate").with(as(admin))).andExpect(status().isNotFound());
    }

    @Test
    void anyUserChangesTheirOwnPasswordWithTheCurrentOne() throws Exception {
        String id = unique();
        register(adminToken(), "pw-" + id, "P" + id);
        String current = login("pw-" + id, USER_PASSWORD);
        String other = login("pw-" + id, USER_PASSWORD);

        mvc.perform(post("/api/me/password").with(as(current)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + USER_PASSWORD + "\",\"newPassword\":\"New-passw0rd\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"pw-" + id + "\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        assertThat(login("pw-" + id, "New-passw0rd")).isNotBlank();
        mvc.perform(get("/api/me").with(as(current))).andExpect(status().isOk());
        mvc.perform(get("/api/me").with(as(other))).andExpect(status().isUnauthorized());
    }

    @Test
    void changingPasswordRequiresTheCorrectCurrentPassword() throws Exception {
        String token = studentToken();

        mvc.perform(post("/api/me/password").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-password\",\"newPassword\":\"New-passw0rd\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    @Test
    void newPasswordMustBeValidAndDifferent() throws Exception {
        String token = professorToken();

        mvc.perform(post("/api/me/password").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + USER_PASSWORD + "\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("newPassword"));
        mvc.perform(post("/api/me/password").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + USER_PASSWORD + "\",\"newPassword\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changingPasswordNeedsAToken() throws Exception {
        mvc.perform(post("/api/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"New-passw0rd\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userManagementEndpointsAreAdminOnly() throws Exception {
        assertAdminOnly(token -> post("/api/users/students").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                .content(student("authz-user", USER_PASSWORD, "a@example.com", "AUTHZ1")));
        assertAdminOnly(token -> get("/api/users").with(as(token)));
        assertAdminOnly(token -> get("/api/users/1").with(as(token)));
        assertAdminOnly(token -> post("/api/users/1/deactivate").with(as(token)));
        assertAdminOnly(token -> post("/api/users/1/reactivate").with(as(token)));
    }
}
