package pt.ua.juryflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.ua.juryflow.ApiIntegrationTest;

class PasswordStorageIT extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void passwordsAreStoredAsBcryptHashesAndNeverReturned() throws Exception {
        String admin = adminToken();
        String username = "hash-" + unique();
        String body = mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Secret-pass-1\",\"fullName\":\"Hash Check\","
                                + "\"email\":\"" + username + "@example.com\",\"studentNumber\":\"" + unique() + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        String stored = jdbc.queryForObject("select password_hash from users where username = ?", String.class, username);
        assertThat(stored).startsWith("$2").hasSize(60).doesNotContain("Secret-pass-1");
        assertThat(body).doesNotContain("Secret-pass-1").doesNotContain(stored).doesNotContainIgnoringCase("passwordHash");
    }
}
