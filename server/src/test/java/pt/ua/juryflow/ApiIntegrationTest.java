package pt.ua.juryflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/** Helpers for HTTP-level integration tests: users with tokens, and shortcuts to create courses and editions. */
@AutoConfigureMockMvc
public abstract class ApiIntegrationTest extends PostgresIntegrationTest {

    protected static final String USER_PASSWORD = "Passw0rd-test";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected static String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /** Adds the bearer token header; a null token sends the request anonymously. */
    protected static RequestPostProcessor as(String token) {
        return request -> {
            if (token != null) {
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            return request;
        };
    }

    protected String adminToken() throws Exception {
        return login(ADMIN_USERNAME, ADMIN_PASSWORD);
    }

    protected User newStudent() {
        String id = unique();
        return userRepository.save(User.student(
                "stu-" + id, passwordEncoder.encode(USER_PASSWORD), "Student " + id, id + "@example.com", "N" + id));
    }

    protected User newProfessor() {
        String id = unique();
        return userRepository.save(User.professor(
                "prof-" + id, passwordEncoder.encode(USER_PASSWORD), "Professor " + id, id + "@example.com"));
    }

    protected String studentToken() throws Exception {
        return login(newStudent().getUsername(), USER_PASSWORD);
    }

    /** A professor who is not an administrator. */
    protected String professorToken() throws Exception {
        return login(newProfessor().getUsername(), USER_PASSWORD);
    }

    protected String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    protected long createCourse(String adminToken) throws Exception {
        String body = mvc.perform(post("/api/courses").with(as(adminToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"C" + unique() + "\",\"name\":\"Course " + unique() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected long createEdition(String adminToken, long courseId, String academicYear) throws Exception {
        String body = mvc.perform(post("/api/courses/" + courseId + "/editions").with(as(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYear\":\"" + academicYear + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected long createEdition(String adminToken) throws Exception {
        return createEdition(adminToken, createCourse(adminToken), "2025/2026");
    }

    /** The endpoint must answer 401 without a token and 403 to a student and to a non-admin professor. */
    protected void assertAdminOnly(Function<String, RequestBuilder> request) throws Exception {
        mvc.perform(request.apply(null))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(request.apply(studentToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(request.apply(professorToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}
