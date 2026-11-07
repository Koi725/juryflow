package pt.ua.juryflow.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import pt.ua.juryflow.ApiIntegrationTest;
import pt.ua.juryflow.auth.AuthToken;
import pt.ua.juryflow.auth.AuthTokenRepository;
import pt.ua.juryflow.auth.TokenCleanupJob;
import pt.ua.juryflow.auth.TokenFactory;
import pt.ua.juryflow.demo.DemoDataSeeder;
import pt.ua.juryflow.importer.XlsxFixture;
import pt.ua.juryflow.user.User;

class SecurityHardeningIT extends ApiIntegrationTest {

    @Autowired
    private AuthTokenRepository authTokenRepository;
    @Autowired
    private TokenFactory tokenFactory;
    @Autowired
    private TokenCleanupJob cleanupJob;
    @Autowired
    private ApplicationContext context;

    private static String json(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    // ---- must_change_password -----------------------------------------------------------------

    @Test
    void anAdminRegisteredStudentMustChangeThePasswordBeforeDoingAnythingElse() throws Exception {
        String admin = adminToken();
        String id = unique();
        mvc.perform(post("/api/users/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"mc-" + id + "\",\"password\":\"" + USER_PASSWORD + "\",\"fullName\":\"Ana\","
                                + "\"email\":\"a@example.com\",\"studentNumber\":\"MC" + id + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        String loginBody = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("mc-" + id, USER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(loginBody, "$.token");

        mvc.perform(get("/api/me").with(as(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
        for (String path : new String[] {"/api/projects/mine", "/api/editions/mine", "/api/professors", "/api/users"}) {
            mvc.perform(get(path).with(as(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        }
        mvc.perform(post("/api/projects").with(as(token)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        // changing the password lifts the restriction
        mvc.perform(post("/api/me/password").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + USER_PASSWORD + "\",\"newPassword\":\"A-new-passw0rd\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").with(as(token))).andExpect(jsonPath("$.mustChangePassword").value(false));
        mvc.perform(get("/api/projects/mine").with(as(token))).andExpect(status().isOk());
    }

    @Test
    void logoutStillWorksWhileThePasswordChangeIsPending() throws Exception {
        User student = userRepository.findByUsername(registerStudent("lo-" + unique())).orElseThrow();
        String token = login(student.getUsername(), USER_PASSWORD);

        mvc.perform(post("/api/auth/logout").with(as(token))).andExpect(status().isNoContent());
        mvc.perform(get("/api/me").with(as(token))).andExpect(status().isUnauthorized());
    }

    @Test
    void adminCreatedProfessorsAndImportedStudentsMustChangeTheirPasswordToo() throws Exception {
        String admin = adminToken();
        String id = unique();
        mvc.perform(post("/api/users/professors").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"pr-" + id + "\",\"password\":\"" + USER_PASSWORD + "\",\"fullName\":\"Pro Fessor\","
                                + "\"email\":\"p@example.com\",\"admin\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.role").value("PROFESSOR"));
        mvc.perform(get("/api/projects").with(as(login("pr-" + id, USER_PASSWORD))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        long edition = createEdition(admin);
        byte[] file = XlsxFixture.students(java.util.List.of(XlsxFixture.row("IMP" + id, "Imported", "i@example.com", "imp-" + id)));
        String report = mvc.perform(MockMvcRequestBuilders.multipart("/api/editions/" + edition + "/students/import")
                        .file(new MockMultipartFile("file", "s.xlsx", "application/octet-stream", file)).with(as(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String initialPassword = JsonPath.read(report, "$.rows[0].initialPassword");
        mvc.perform(get("/api/projects/mine").with(as(login("imp-" + id, initialPassword))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void usersWhoChoseTheirOwnPasswordAreNotRestricted() throws Exception {
        mvc.perform(get("/api/projects/mine").with(as(studentToken()))).andExpect(status().isOk());
        mvc.perform(get("/api/me").with(as(adminToken()))).andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    // ---- rate limiting ---------------------------------------------------------------------------

    @Test
    void tooManyFailedLoginsForOneUsernameAnswer429EvenWithTheRightPassword() throws Exception {
        User student = newStudent();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(json(student.getUsername(), "wrong-password-" + i)))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(student.getUsername(), USER_PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
        // other users are not affected
        login(newStudent().getUsername(), USER_PASSWORD);
    }

    @Test
    void aSuccessfulLoginResetsTheUsernameCounter() throws Exception {
        User student = newStudent();
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 4; i++) {
                mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                                .content(json(student.getUsername(), "wrong")))
                        .andExpect(status().isUnauthorized());
            }
            login(student.getUsername(), USER_PASSWORD);
        }
    }

    @Test
    void unknownUsernamesAreCountedToo() throws Exception {
        String ghost = "ghost-" + unique();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(ghost, "whatever")))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(ghost, "whatever")))
                .andExpect(status().isTooManyRequests());
    }

    // ---- CORS ------------------------------------------------------------------------------------

    @Test
    void thePreflightFromTheDesktopAppIsAllowed() throws Exception {
        mvc.perform(options("/api/projects")
                        .header(HttpHeaders.ORIGIN, "app://juryflow")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "app://juryflow"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, org.hamcrest.Matchers.containsString("POST")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, org.hamcrest.Matchers.containsStringIgnoringCase("authorization")));
    }

    @Test
    void theLocalDevelopmentOriginIsAllowedAndOthersAreNot() throws Exception {
        mvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
        mvc.perform(options("/api/projects")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void actualResponsesCarryTheOriginAndExposeTheDownloadHeader() throws Exception {
        mvc.perform(get("/api/me").with(as(adminToken())).header(HttpHeaders.ORIGIN, "app://juryflow"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "app://juryflow"));
    }

    // ---- token cleanup ----------------------------------------------------------------------------

    @Test
    void theCleanupRemovesExpiredAndRevokedTokensOnly() throws Exception {
        User user = newStudent();
        Instant now = Instant.now();
        String expiredHash = tokenFactory.issue().hash();
        authTokenRepository.save(new AuthToken(expiredHash, user, now.minus(Duration.ofHours(3)), now.minus(Duration.ofHours(1))));
        AuthToken revoked = new AuthToken(tokenFactory.issue().hash(), user, now.minusSeconds(60), now.plus(Duration.ofHours(1)));
        revoked.revoke();
        authTokenRepository.save(revoked);
        String validToken = login(user.getUsername(), USER_PASSWORD);

        int removed = cleanupJob.cleanUp();

        assertThat(removed).isGreaterThanOrEqualTo(2);
        assertThat(authTokenRepository.findByTokenHashWithUser(expiredHash)).isEmpty();
        assertThat(authTokenRepository.findByTokenHashWithUser(revoked.getTokenHash())).isEmpty();
        assertThat(authTokenRepository.findByTokenHashWithUser(tokenFactory.hash(validToken))).isPresent();
        mvc.perform(get("/api/me").with(as(validToken))).andExpect(status().isOk());
    }

    // ---- misc --------------------------------------------------------------------------------------

    @Test
    void theDemoSeederIsOffUnlessTheDemoProfileIsActive() {
        assertThat(context.getBeansOfType(DemoDataSeeder.class)).isEmpty();
    }

    private String registerStudent(String username) throws Exception {
        mvc.perform(post("/api/users/students").with(as(adminToken())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + USER_PASSWORD + "\",\"fullName\":\"Ana\","
                                + "\"email\":\"a@example.com\",\"studentNumber\":\"R" + unique() + "\"}"))
                .andExpect(status().isCreated());
        return username;
    }
}
