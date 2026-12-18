package pt.ua.juryflow.client.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.io.ByteArrayOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.api.DownloadedFile;
import pt.ua.juryflow.client.common.api.Json;
import pt.ua.juryflow.client.common.api.Multipart;

/**
 * The whole project lifecycle against the real server (demo profile), through the client's HTTP layer (no UI):
 * admin enrols two students, forced password change, proposal, evaluation, approval with a supervisor, two deliverables,
 * supervisor review, defence with three jury members, session record, grading by all three, minutes (JSON and PDF),
 * closing, and the student's own grade.
 *
 * Skipped unless {@code -De2e.baseUrl=...} and {@code -De2e.demoPassword=...} are set (scripts/fx-e2e.sh does it).
 * Optional: {@code -De2e.adminUser}, {@code -De2e.adminPassword} (default: the demo admin "marta" with the demo password).
 */
@Tag("e2e")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LifecycleE2ETest {

    private static final ObjectMapper JSON = Json.mapper();

    private static String baseUrl;
    private static String demoPassword;
    private static String adminUser;
    private static String adminPassword;

    // State shared by the ordered steps.
    private static final String SUFFIX = Long.toString(System.currentTimeMillis(), 36);
    private static final String ALICE = "alice." + SUFFIX;
    private static final String BOB = "bob." + SUFFIX;
    private static final String INITIAL = "Init-" + SUFFIX + "-A1";
    private static final String CHOSEN = "Chosen-" + SUFFIX + "-A2";
    private static final String THEME = "FX e2e lifecycle project " + SUFFIX;

    private static ApiClient admin;
    private static ApiClient marta;
    private static ApiClient student;
    private static ApiClient supervisor;
    private static ApiClient rui;
    private static ApiClient sofia;
    private static long editionId;
    private static long aliceId;
    private static long bobId;
    private static long projectId;
    private static long carlosId;
    private static long ruiId;
    private static long sofiaId;
    private static long martaId;
    private static long firstDeliverableId;

    @BeforeAll
    static void configure() {
        baseUrl = System.getProperty("e2e.baseUrl");
        demoPassword = System.getProperty("e2e.demoPassword");
        Assumptions.assumeTrue(baseUrl != null && !baseUrl.isBlank() && demoPassword != null && !demoPassword.isBlank(),
                "set -De2e.baseUrl and -De2e.demoPassword to run the end-to-end test");
        adminUser = System.getProperty("e2e.adminUser", "marta");
        adminPassword = System.getProperty("e2e.adminPassword", demoPassword);
    }

    private static ApiClient client() {
        return new ApiClient(baseUrl, Duration.ofSeconds(30));
    }

    private static ApiClient login(String username, String password) {
        ApiClient api = client();
        JsonNode answer = api.postAnonymous("/api/auth/login", Map.of("username", username, "password", password), JsonNode.class);
        api.setToken(answer.path("token").asText());
        return api;
    }

    private static long idOf(ApiClient api, String username) {
        for (JsonNode professor : api.get("/api/professors", JsonNode.class)) {
            if (professor.path("username").asText().equals(username)) {
                return professor.path("id").asLong();
            }
        }
        throw new AssertionError("no professor " + username);
    }

    private static ObjectNode obj() {
        return JSON.createObjectNode();
    }

    private static byte[] pdf() {
        return "%PDF-1.4\n% FX e2e milestone\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n"
                .getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] zip() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("report.txt"));
            zip.write("Final report and source code of the FX e2e project".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    @Test
    @Order(1)
    void healthAndAdminSignIn() {
        ApiClient anonymous = client();
        JsonNode health = anonymous.get("/api/health", JsonNode.class);
        assertThat(health.path("status").asText()).isEqualTo("UP");
        admin = login(adminUser, adminPassword);
        assertThat(admin.get("/api/me", JsonNode.class).path("role").asText()).isEqualTo("PROFESSOR");
        for (JsonNode edition : admin.get("/api/editions/mine", JsonNode.class)) {
            if (edition.path("academicYear").asText().equals("2026/2027")) {
                editionId = edition.path("id").asLong();
            }
        }
        assertThat(editionId).as("the demo edition 2026/2027").isPositive();
        carlosId = idOf(admin, "carlos");
        ruiId = idOf(admin, "rui");
        sofiaId = idOf(admin, "sofia");
        martaId = idOf(admin, "marta");
        marta = login("marta", demoPassword);
    }

    @Test
    @Order(2)
    void adminRegistersAndEnrolsTwoStudents() {
        List<Long> ids = new ArrayList<>();
        for (String username : List.of(ALICE, BOB)) {
            ObjectNode body = obj();
            body.put("username", username).put("password", INITIAL).put("fullName", "Student " + username)
                    .put("email", username + "@students.example")
                    .put("studentNumber", "E" + SUFFIX + (username.equals(ALICE) ? "A" : "B"));
            JsonNode created = admin.post("/api/users/students", body, JsonNode.class);
            assertThat(created.path("mustChangePassword").asBoolean()).isTrue();
            ids.add(created.path("id").asLong());
        }
        aliceId = ids.get(0);
        bobId = ids.get(1);
        ObjectNode enrol = obj();
        enrol.putArray("studentIds").add(aliceId).add(bobId);
        JsonNode result = admin.post("/api/editions/" + editionId + "/students", enrol, JsonNode.class);
        assertThat(result.path("enrolled")).hasSize(2);
    }

    @Test
    @Order(3)
    void studentMustChangePasswordFirst() {
        student = login(ALICE, INITIAL);
        assertThatThrownBy(() -> student.get("/api/projects/mine", JsonNode.class))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.status()).isEqualTo(403);
                    assertThat(e.isPasswordChangeRequired()).isTrue();
                });
        ObjectNode change = obj();
        change.put("currentPassword", INITIAL).put("newPassword", CHOSEN);
        student.post("/api/me/password", change, Void.class);
        student = login(ALICE, CHOSEN);
        assertThat(student.get("/api/projects/mine", JsonNode.class)).isEmpty();
    }

    @Test
    @Order(4)
    void studentProposesAndProfessorApproves() {
        ObjectNode proposal = obj();
        proposal.put("editionId", editionId).put("theme", THEME)
                .put("summary", "A project created by the JavaFX end-to-end test to prove the whole workflow, from proposal to closed minutes.")
                .putArray("memberIds").add(bobId);
        JsonNode created = student.post("/api/projects", proposal, JsonNode.class);
        projectId = created.path("id").asLong();
        assertThat(created.path("state").asText()).isEqualTo("PROPOSED");

        supervisor = login("carlos", demoPassword);
        // The demo admin (also a professor) evaluates and later sits on the jury.
        assertThat(marta.post("/api/projects/" + projectId + "/evaluation", null, JsonNode.class).path("state").asText())
                .isEqualTo("UNDER_EVALUATION");
        ObjectNode decision = obj();
        decision.put("decision", "APPROVE").put("comment", "Good scope for the semester.").put("supervisorId", carlosId);
        JsonNode approved = marta.post("/api/projects/" + projectId + "/decision", decision, JsonNode.class);
        assertThat(approved.path("state").asText()).isEqualTo("SUPERVISOR_ASSIGNED");
        assertThat(approved.path("supervisor").path("id").asLong()).isEqualTo(carlosId);
    }

    @Test
    @Order(5)
    void studentUploadsIntermediateAndFinalDeliverables() throws Exception {
        JsonNode rows = student.get("/api/projects/" + projectId + "/deliverables", JsonNode.class);
        long intermediate = 0;
        long finalMilestone = 0;
        for (JsonNode row : rows) {
            String type = row.path("milestone").path("type").asText();
            if (type.equals("FINAL")) {
                finalMilestone = row.path("milestone").path("id").asLong();
            } else if (intermediate == 0) {
                intermediate = row.path("milestone").path("id").asLong();
            }
        }
        JsonNode first = student.postMultipart("/api/projects/" + projectId + "/deliverables", new Multipart()
                .text("milestoneId", Long.toString(intermediate)).text("notes", "First version of the architecture.")
                .file("file", "milestone-1.pdf", "application/pdf", pdf()), JsonNode.class);
        firstDeliverableId = first.path("id").asLong();
        assertThat(first.path("fileName").asText()).isEqualTo("milestone-1.pdf");
        DownloadedFile back = student.download("/api/deliverables/" + firstDeliverableId + "/download", "x");
        assertThat(back.content()).isEqualTo(pdf());

        JsonNode last = student.postMultipart("/api/projects/" + projectId + "/deliverables", new Multipart()
                .text("milestoneId", Long.toString(finalMilestone))
                .file("file", "final-report.zip", "application/zip", zip()), JsonNode.class);
        assertThat(last.path("fileName").asText()).isEqualTo("final-report.zip");
        assertThat(student.get("/api/projects/" + projectId, JsonNode.class).path("state").asText()).isEqualTo("FINAL_SUBMITTED");
        assertThatThrownBy(() -> student.get("/api/projects/" + projectId + "/my-grade", JsonNode.class))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("GRADE_NOT_AVAILABLE"));
    }

    @Test
    @Order(6)
    void supervisorCommentsAndAcknowledges() {
        JsonNode awaiting = supervisor.get("/api/deliverables/awaiting-review", JsonNode.class);
        assertThat(awaiting.toString()).contains(THEME);
        ObjectNode comment = obj();
        comment.put("text", "Looks good, keep the data model up to date.");
        JsonNode commented = supervisor.post("/api/deliverables/" + firstDeliverableId + "/comments", comment, JsonNode.class);
        assertThat(commented.path("comments")).isNotEmpty();
        JsonNode acknowledged = supervisor.post("/api/deliverables/" + firstDeliverableId + "/acknowledge", null, JsonNode.class);
        assertThat(acknowledged.path("acknowledged").asBoolean(true)).isTrue();
    }

    @Test
    @Order(7)
    void supervisorSchedulesTheDefenceWithThreeJuryMembers() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        ObjectNode defence = obj();
        defence.put("date", "2027-07-%02d".formatted(1 + random.nextInt(28)))
                .put("time", "%02d:00".formatted(8 + random.nextInt(10))).put("room", "Room C1").put("durationMin", 45)
                .putArray("juryIds").add(ruiId).add(sofiaId).add(martaId);
        JsonNode scheduled = supervisor.put("/api/projects/" + projectId + "/defence", defence, JsonNode.class);
        assertThat(scheduled.path("jury")).hasSize(3);
        assertThat(student.get("/api/projects/" + projectId, JsonNode.class).path("state").asText()).isEqualTo("DEFENCE_SCHEDULED");
    }

    @Test
    @Order(8)
    void juryRecordsAndClosesTheSession() {
        rui = login("rui", demoPassword);
        JsonNode session = rui.get("/api/projects/" + projectId + "/session", JsonNode.class);
        ObjectNode body = obj();
        ArrayNode attendance = body.putArray("attendance");
        for (JsonNode a : session.path("attendance")) {
            attendance.addObject().put("personId", a.path("person").path("id").asLong()).put("role", a.path("role").asText()).put("present", true);
        }
        ArrayNode times = body.putArray("times");
        for (JsonNode t : session.path("times")) {
            times.addObject().put("party", t.path("party").asText()).put("plannedMin", t.path("plannedMin").asInt())
                    .put("usedMin", Math.max(1, t.path("plannedMin").asInt()));
        }
        body.putArray("behaviour");
        rui.put("/api/projects/" + projectId + "/session", body, JsonNode.class);
        JsonNode closed = rui.post("/api/projects/" + projectId + "/session/close", body, JsonNode.class);
        assertThat(closed.path("closed").asBoolean()).isTrue();
        assertThat(rui.get("/api/projects/" + projectId, JsonNode.class).path("state").asText()).isEqualTo("DEFENDED");
    }

    @Test
    @Order(9)
    void allThreeJuryMembersGradeAndSubmit() {
        sofia = login("sofia", demoPassword);
        grade(rui, 14);
        grade(sofia, 15);
        grade(marta, 16);
        assertThat(marta.get("/api/projects/" + projectId, JsonNode.class).path("state").asText()).isEqualTo("GRADED");
        JsonNode grades = marta.get("/api/projects/" + projectId + "/grades", JsonNode.class);
        assertThat(grades).hasSize(2);
        for (JsonNode row : grades) {
            assertThat(row.path("finalGrade").asDouble()).isBetween(14.0, 16.0);
        }
    }

    private void grade(ApiClient jury, int score) {
        JsonNode sheet = jury.get("/api/projects/" + projectId + "/grading", JsonNode.class);
        ObjectNode scores = obj();
        ObjectNode byStudent = scores.putObject("scores");
        for (JsonNode s : sheet.path("students")) {
            ObjectNode cells = byStudent.putObject(Long.toString(s.path("id").asLong()));
            for (JsonNode c : sheet.path("criteria")) {
                cells.put(Long.toString(c.path("id").asLong()), score);
            }
        }
        jury.post("/api/projects/" + projectId + "/grading/submit", scores, JsonNode.class);
    }

    @Test
    @Order(10)
    void minutesJsonAndPdfThenCloseThenStudentSeesTheGrade() {
        JsonNode minutes = marta.get("/api/projects/" + projectId + "/minutes", JsonNode.class);
        assertThat(minutes.path("official").asBoolean()).isTrue();
        assertThat(minutes.toString()).contains(THEME);
        DownloadedFile pdf = marta.download("/api/projects/" + projectId + "/minutes.pdf", "minutes.pdf");
        assertThat(new String(pdf.content(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        assertThat(pdf.size()).isGreaterThan(1000);
        assertThat(pdf.contentType()).contains("pdf");

        JsonNode closed = marta.post("/api/projects/" + projectId + "/close", null, JsonNode.class);
        assertThat(closed).isNotNull();
        assertThat(marta.get("/api/projects/" + projectId, JsonNode.class).path("state").asText()).isEqualTo("CLOSED");

        JsonNode mine = student.get("/api/projects/" + projectId + "/my-grade", JsonNode.class);
        assertThat(mine.path("finalGrade").asDouble()).isBetween(14.0, 16.0);
        assertThat(mine.path("scale").asInt()).isEqualTo(20);
        assertThat(mine.path("studentId").asLong()).isEqualTo(aliceId);
    }
}
