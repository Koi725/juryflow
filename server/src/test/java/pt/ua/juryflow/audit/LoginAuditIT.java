package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pt.ua.juryflow.ApiIntegrationTest;
import pt.ua.juryflow.user.User;

class LoginAuditIT extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private ResultActions attempt(String username, String password, String address) throws Exception {
        return mvc.perform(post("/api/auth/login").with(from(address)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }

    /** Rows of one username, newest first, as the admin endpoint returns them. */
    private List<java.util.Map<String, Object>> rowsOf(String username) throws Exception {
        String body = mvc.perform(get("/api/admin/audit/logins?size=100").with(as(adminToken())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.items[?(@.username=='" + username + "')]");
    }

    @Test
    void successfulAndFailedAttemptsAreRecordedWithUserAddressAndTime() throws Exception {
        User student = newStudent();
        attempt(student.getUsername(), "wrong-password", "10.9.8.7").andExpect(status().isUnauthorized());
        attempt(student.getUsername(), USER_PASSWORD, "10.9.8.7").andExpect(status().isOk());

        List<java.util.Map<String, Object>> rows = rowsOf(student.getUsername());
        assertThat(rows).hasSize(2);
        // newest first
        assertThat(rows.get(0)).containsEntry("success", true).containsEntry("failureReason", null)
                .containsEntry("address", "10.9.8.7").containsEntry("userId", student.getId().intValue());
        assertThat(rows.get(1)).containsEntry("success", false).containsEntry("failureReason", "WRONG_PASSWORD")
                .containsEntry("userId", student.getId().intValue());
        assertThat((Integer) rows.get(0).get("id")).isGreaterThan((Integer) rows.get(1).get("id"));
        assertThat(rows.get(0).get("at")).isNotNull();
        assertThat(rows.toString()).doesNotContain("wrong-password").doesNotContain(USER_PASSWORD);
    }

    @Test
    void unknownAndInactiveUsersAreRecordedWithTheirReason() throws Exception {
        String ghost = "ghost-" + unique();
        attempt(ghost, "whatever-pass", "10.9.8.8").andExpect(status().isUnauthorized());
        User inactive = newStudent();
        inactive.deactivate();
        userRepository.save(inactive);
        attempt(inactive.getUsername(), USER_PASSWORD, "10.9.8.8").andExpect(status().isUnauthorized());

        assertThat(rowsOf(ghost)).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("userId", null)
                        .containsEntry("failureReason", "UNKNOWN_USER").containsEntry("success", false));
        assertThat(rowsOf(inactive.getUsername())).singleElement()
                .satisfies(row -> assertThat(row).containsEntry("failureReason", "INACTIVE_USER"));
    }

    @Test
    void blockedAttemptsAreRecordedToo() throws Exception {
        String username = newStudent().getUsername();
        for (int i = 0; i < 5; i++) {
            attempt(username, "wrong-password", "10.9.8.9").andExpect(status().isUnauthorized());
        }
        attempt(username, "wrong-password", "10.9.8.9").andExpect(status().isTooManyRequests());

        List<java.util.Map<String, Object>> rows = rowsOf(username);
        assertThat(rows).hasSize(6);
        assertThat(rows.get(0)).containsEntry("failureReason", "RATE_LIMITED");
        assertThat(rows.subList(1, 6)).allSatisfy(row -> assertThat(row).containsEntry("failureReason", "WRONG_PASSWORD"));
    }

    @Test
    void aMalformedLoginIsNotAnAttemptAndLeavesNoRow() throws Exception {
        Integer before = jdbc.queryForObject("select count(*) from auth_events", Integer.class);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select count(*) from auth_events", Integer.class)).isEqualTo(before);
    }

    @Test
    void theLogIsPagedAndOnlyAdminsReadIt() throws Exception {
        for (int i = 0; i < 3; i++) {
            attempt("pager-" + unique(), "wrong-password", "10.9.8.10").andExpect(status().isUnauthorized());
        }
        String admin = adminToken();

        mvc.perform(get("/api/admin/audit/logins?page=0&size=2").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.items[0].id").isNumber());
        mvc.perform(get("/api/admin/audit/logins").with(as(admin)))
                .andExpect(jsonPath("$.size").value(20));
        mvc.perform(get("/api/admin/audit/logins?page=-1").with(as(admin))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/audit/logins?size=0").with(as(admin))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/audit/logins?size=101").with(as(admin))).andExpect(status().isBadRequest());
        assertAdminOnly(token -> get("/api/admin/audit/logins").with(as(token)));
    }

    @Test
    void auditRowsCannotBeChangedOrDeleted() throws Exception {
        User student = newStudent();
        attempt(student.getUsername(), USER_PASSWORD, "10.9.8.11").andExpect(status().isOk());
        Long id = jdbc.queryForObject("select max(id) from auth_events where username = ?", Long.class, student.getUsername());

        assertThatThrownBy(() -> jdbc.update("update auth_events set success = false, failure_reason = 'X' where id = ?", id))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("delete from auth_events where id = ?", id))
                .hasMessageContaining("append-only");
    }
}
