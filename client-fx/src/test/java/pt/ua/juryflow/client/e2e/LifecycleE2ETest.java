package pt.ua.juryflow.client.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.admin.model.EnrolmentResult;
import pt.ua.juryflow.client.admin.model.RegisterStudentRequest;
import pt.ua.juryflow.client.common.AppServices;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.api.DownloadedFile;
import pt.ua.juryflow.client.common.model.MilestoneType;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.defence.model.DefenceResponse;
import pt.ua.juryflow.client.defence.model.ScheduleDefenceRequest;
import pt.ua.juryflow.client.defence.model.SessionRequest;
import pt.ua.juryflow.client.defence.model.SessionResponse;
import pt.ua.juryflow.client.deliverable.model.DeliverableRowResponse;
import pt.ua.juryflow.client.deliverable.model.SubmissionResponse;
import pt.ua.juryflow.client.grading.model.FinalGradeResponse;
import pt.ua.juryflow.client.grading.model.GradingSheetResponse;
import pt.ua.juryflow.client.grading.model.ScoresRequest;
import pt.ua.juryflow.client.minutes.model.MinutesResponse;
import pt.ua.juryflow.client.project.model.CreateProposalRequest;
import pt.ua.juryflow.client.project.model.DecisionKind;
import pt.ua.juryflow.client.project.model.DecisionRequest;
import pt.ua.juryflow.client.project.model.MyGradeResponse;

/**
 * The whole project lifecycle against the real server (demo profile), through the client's service classes (no UI):
 * admin enrols two students, forced password change, proposal, evaluation, approval with a supervisor, two deliverables,
 * supervisor review, defence with three jury members, session record, grading by all three, minutes (JSON and PDF),
 * closing, and the student's own grade.
 *
 * Skipped unless {@code -De2e.baseUrl=...} and {@code -De2e.demoPassword=...} are set (scripts/fx-e2e.sh does it).
 * Optional: {@code -De2e.adminUser}, {@code -De2e.adminPassword} (default: the demo admin "marta").
 */
@Tag("e2e")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LifecycleE2ETest {

    private static final String SUFFIX = Long.toString(System.currentTimeMillis(), 36);
    private static final String ALICE = "alice." + SUFFIX;
    private static final String BOB = "bob." + SUFFIX;
    private static final String INITIAL = "Init-" + SUFFIX + "-A1";
    private static final String CHOSEN = "Chosen-" + SUFFIX + "-A2";
    private static final String THEME = "FX e2e lifecycle project " + SUFFIX;

    private static String baseUrl;
    private static String demoPassword;
    private static String adminUser;
    private static String adminPassword;

    private static AppServices admin;
    private static AppServices marta;
    private static AppServices student;
    private static AppServices supervisor;
    private static AppServices rui;
    private static AppServices sofia;
    private static long editionId;
    private static long aliceId;
    private static long bobId;
    private static long projectId;
    private static long carlosId;
    private static long ruiId;
    private static long sofiaId;
    private static long martaId;
    private static long firstSubmissionId;
    private static Path pdfFile;
    private static byte[] pdfBytes;

    @BeforeAll
    static void configure() {
        baseUrl = System.getProperty("e2e.baseUrl");
        demoPassword = System.getProperty("e2e.demoPassword");
        Assumptions.assumeTrue(baseUrl != null && !baseUrl.isBlank() && demoPassword != null && !demoPassword.isBlank(),
                "set -De2e.baseUrl and -De2e.demoPassword to run the end-to-end test");
        adminUser = System.getProperty("e2e.adminUser", "marta");
        adminPassword = System.getProperty("e2e.adminPassword", demoPassword);
    }

    private static AppServices login(String username, String password) {
        AppServices services = new AppServices(new ApiClient(baseUrl, Duration.ofSeconds(30)));
        services.auth().login(username, password);
        return services;
    }

    private static long professorId(String username) {
        return admin.professors().listActive().stream().filter(p -> p.username().equals(username))
                .findFirst().map(UserResponse::id).orElseThrow(() -> new AssertionError("no professor " + username));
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
        AppServices anonymous = new AppServices(new ApiClient(baseUrl, Duration.ofSeconds(30)));
        assertThat(anonymous.health().check().isUp()).isTrue();
        admin = login(adminUser, adminPassword);
        assertThat(admin.auth().me().isProfessor()).isTrue();
        editionId = admin.editions().mine().stream().filter(e -> e.academicYear().equals("2026/2027"))
                .findFirst().orElseThrow(() -> new AssertionError("demo edition 2026/2027")).id();
        carlosId = professorId("carlos");
        ruiId = professorId("rui");
        sofiaId = professorId("sofia");
        martaId = professorId("marta");
        marta = login("marta", demoPassword);
    }

    @Test
    @Order(2)
    void adminRegistersAndEnrolsTwoStudents() {
        List<Long> ids = new ArrayList<>();
        for (String username : List.of(ALICE, BOB)) {
            UserResponse created = admin.users().createStudent(new RegisterStudentRequest(username, INITIAL,
                    "Student " + username, username + "@students.example", "E" + SUFFIX + (username.equals(ALICE) ? "A" : "B")));
            assertThat(created.mustChangePassword()).isTrue();
            ids.add(created.id());
        }
        aliceId = ids.get(0);
        bobId = ids.get(1);
        EnrolmentResult result = admin.editionAdmin().enrol(editionId, ids);
        assertThat(result.enrolled()).hasSize(2);
    }

    @Test
    @Order(3)
    void studentMustChangePasswordFirst() {
        student = login(ALICE, INITIAL);
        assertThatThrownBy(() -> student.projects().mine()).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.status()).isEqualTo(403);
            assertThat(e.isPasswordChangeRequired()).isTrue();
        });
        student.auth().changePassword(INITIAL, CHOSEN);
        student = login(ALICE, CHOSEN);
        assertThat(student.projects().mine()).isEmpty();
    }

    @Test
    @Order(4)
    void studentProposesAndProfessorApproves() {
        ProjectResponse created = student.projects().createProposal(new CreateProposalRequest(editionId, THEME,
                "A project created by the JavaFX end-to-end test to prove the whole workflow, from proposal to closed minutes.",
                List.of(bobId)));
        projectId = created.id();
        assertThat(created.state()).isEqualTo(WorkflowState.PROPOSED);

        supervisor = login("carlos", demoPassword);
        assertThat(marta.projects().startEvaluation(projectId).state()).isEqualTo(WorkflowState.UNDER_EVALUATION);
        ProjectResponse approved = marta.projects().decide(projectId,
                new DecisionRequest(DecisionKind.APPROVE, "Good scope for the semester.", carlosId));
        assertThat(approved.state()).isEqualTo(WorkflowState.SUPERVISOR_ASSIGNED);
        assertThat(approved.supervisor().id()).isEqualTo(carlosId);
    }

    @Test
    @Order(5)
    void studentUploadsIntermediateAndFinalDeliverables(@TempDir Path dir) throws Exception {
        List<DeliverableRowResponse> rows = student.deliverables().list(projectId);
        long intermediate = rows.stream().filter(r -> r.milestone().type() == MilestoneType.INTERMEDIATE)
                .findFirst().orElseThrow().milestone().id();
        long finalMilestone = rows.stream().filter(r -> r.milestone().type() == MilestoneType.FINAL)
                .findFirst().orElseThrow().milestone().id();

        pdfBytes = "%PDF-1.4\n% FX e2e milestone\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n"
                .getBytes(StandardCharsets.ISO_8859_1);
        pdfFile = Files.write(dir.resolve("milestone-1.pdf"), pdfBytes);
        SubmissionResponse first = student.deliverables().upload(projectId, intermediate, pdfFile, "First version of the architecture.");
        firstSubmissionId = first.id();
        assertThat(first.fileName()).isEqualTo("milestone-1.pdf");
        assertThat(student.deliverables().download(firstSubmissionId).content()).isEqualTo(pdfBytes);

        Path zipFile = Files.write(dir.resolve("final-report.zip"), zip());
        SubmissionResponse last = student.deliverables().upload(projectId, finalMilestone, zipFile, null);
        assertThat(last.fileName()).isEqualTo("final-report.zip");
        assertThat(student.projects().get(projectId).state()).isEqualTo(WorkflowState.FINAL_SUBMITTED);
        assertThatThrownBy(() -> student.projects().myGrade(projectId))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("GRADE_NOT_AVAILABLE"));
    }

    @Test
    @Order(6)
    void supervisorCommentsAndAcknowledges() {
        assertThat(supervisor.deliverables().awaitingReview()).anyMatch(item -> item.project().id() == projectId);
        SubmissionResponse commented = supervisor.deliverables().comment(firstSubmissionId, "Looks good, keep the data model up to date.");
        assertThat(commented.comments()).isNotEmpty();
        supervisor.deliverables().acknowledge(firstSubmissionId);
    }

    @Test
    @Order(7)
    void supervisorSchedulesTheDefenceWithThreeJuryMembers() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        DefenceResponse scheduled = supervisor.defences().schedule(projectId, new ScheduleDefenceRequest(
                "2027-07-%02d".formatted(1 + random.nextInt(28)), "%02d:00".formatted(8 + random.nextInt(10)), "Room C1", 45,
                List.of(ruiId, sofiaId, martaId)));
        assertThat(scheduled.jury()).hasSize(3);
        assertThat(student.projects().get(projectId).state()).isEqualTo(WorkflowState.DEFENCE_SCHEDULED);
    }

    @Test
    @Order(8)
    void juryRecordsAndClosesTheSession() {
        rui = login("rui", demoPassword);
        SessionResponse session = rui.defences().session(projectId);
        SessionRequest request = new SessionRequest(
                session.attendance().stream().map(a -> new SessionRequest.Attendance(a.person().id(), a.role(), true)).toList(),
                session.times().stream().map(t -> new SessionRequest.Time(t.party(), t.plannedMin(), Math.max(1, t.plannedMin()))).toList(),
                List.of());
        rui.defences().saveSession(projectId, request);
        assertThat(rui.defences().closeSession(projectId, request).closed()).isTrue();
        assertThat(rui.projects().get(projectId).state()).isEqualTo(WorkflowState.DEFENDED);
    }

    @Test
    @Order(9)
    void allThreeJuryMembersGradeAndSubmit() {
        sofia = login("sofia", demoPassword);
        grade(rui, 14);
        grade(sofia, 15);
        grade(marta, 16);
        assertThat(marta.projects().get(projectId).state()).isEqualTo(WorkflowState.GRADED);
        List<FinalGradeResponse> grades = marta.grading().grades(projectId);
        assertThat(grades).hasSize(2);
        grades.forEach(g -> assertThat(g.finalGrade().doubleValue()).isBetween(14.0, 16.0));
    }

    private void grade(AppServices jury, int score) {
        GradingSheetResponse sheet = jury.grading().sheet(projectId);
        Map<Long, Map<Long, BigDecimal>> scores = new HashMap<>();
        sheet.students().forEach(s -> {
            Map<Long, BigDecimal> cells = new HashMap<>();
            sheet.criteria().forEach(c -> cells.put(c.id(), BigDecimal.valueOf(score)));
            scores.put(s.id(), cells);
        });
        jury.grading().submit(projectId, new ScoresRequest(scores));
    }

    @Test
    @Order(10)
    void minutesJsonAndPdfThenCloseThenStudentSeesTheGrade() {
        MinutesResponse minutes = marta.minutes().get(projectId);
        assertThat(minutes.official()).isTrue();
        assertThat(minutes.projectTitle()).isEqualTo(THEME);
        DownloadedFile pdf = marta.minutes().pdf(projectId);
        assertThat(new String(pdf.content(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        assertThat(pdf.size()).isGreaterThan(1000);

        marta.minutes().close(projectId);
        assertThat(marta.projects().get(projectId).state()).isEqualTo(WorkflowState.CLOSED);

        MyGradeResponse mine = student.projects().myGrade(projectId);
        assertThat(mine.finalGrade().doubleValue()).isBetween(14.0, 16.0);
        assertThat(mine.scale()).isEqualTo(20);
        assertThat(mine.studentId()).isEqualTo(aliceId);
    }

    private static long defendedProjectId;
    private static long scheduledProjectId;

    /**
     * Two more projects for the screenshots: one left at DEFENDED (the jury can fill in the grading sheet) and one at
     * DEFENCE_SCHEDULED (the session record can be filled in).
     */
    @Test
    @Order(11)
    void twoMoreProjectsAreLeftOpenForTheScreenshots(@TempDir Path dir) throws Exception {
        defendedProjectId = projectUpTo("d", true, dir);
        scheduledProjectId = projectUpTo("s", false, dir);
        assertThat(rui.projects().get(defendedProjectId).state()).isEqualTo(WorkflowState.DEFENDED);
        assertThat(rui.projects().get(scheduledProjectId).state()).isEqualTo(WorkflowState.DEFENCE_SCHEDULED);
    }

    private long projectUpTo(String tag, boolean closeSession, Path dir) throws Exception {
        List<Long> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (String who : List.of("p", "q")) {
            String username = who + tag + "." + SUFFIX;
            names.add(username);
            ids.add(admin.users().createStudent(new RegisterStudentRequest(username, INITIAL, "Student " + username,
                    username + "@students.example", "E" + SUFFIX + tag + who)).id());
        }
        admin.editionAdmin().enrol(editionId, ids);
        AppServices owner = login(names.get(0), INITIAL);
        owner.auth().changePassword(INITIAL, CHOSEN);
        owner = login(names.get(0), CHOSEN);
        String theme = "FX " + (closeSession ? "defended" : "scheduled") + " project " + SUFFIX;
        long id = owner.projects().createProposal(new CreateProposalRequest(editionId, theme,
                "A second project of the end-to-end run, kept open so that the jury screens can be captured.",
                List.of(ids.get(1)))).id();
        marta.projects().startEvaluation(id);
        marta.projects().decide(id, new DecisionRequest(DecisionKind.APPROVE, "Fine.", carlosId));
        List<DeliverableRowResponse> rows = owner.deliverables().list(id);
        long finalMilestone = rows.stream().filter(r -> r.milestone().type() == MilestoneType.FINAL)
                .findFirst().orElseThrow().milestone().id();
        Path zipFile = Files.write(dir.resolve("final-" + tag + ".zip"), zip());
        owner.deliverables().upload(id, finalMilestone, zipFile, null);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; ; attempt++) {
            try {
                supervisor.defences().schedule(id, new ScheduleDefenceRequest(
                        "2027-08-%02d".formatted(1 + random.nextInt(28)), "%02d:00".formatted(8 + random.nextInt(10)),
                        "Room C2", 45, List.of(ruiId, sofiaId, martaId)));
                break;
            } catch (ApiException e) {
                if (attempt > 8 || !"JURY_DOUBLE_BOOKED".equals(e.code())) {
                    throw e;
                }
            }
        }
        if (closeSession) {
            SessionResponse session = rui.defences().session(id);
            SessionRequest request = new SessionRequest(
                    session.attendance().stream().map(a -> new SessionRequest.Attendance(a.person().id(), a.role(), true)).toList(),
                    session.times().stream().map(t -> new SessionRequest.Time(t.party(), t.plannedMin(), t.plannedMin())).toList(),
                    List.of());
            rui.defences().closeSession(id, request);
        }
        return id;
    }

    /** Written for scripts/fx-capture.sh: who and what the screenshot run should open. */
    @Test
    @Order(12)
    void writeTheStateFile() throws Exception {
        String stateFile = System.getProperty("e2e.stateFile");
        Assumptions.assumeTrue(stateFile != null && !stateFile.isBlank(), "no -De2e.stateFile");
        java.util.Properties state = new java.util.Properties();
        state.setProperty("student", ALICE);
        state.setProperty("password", CHOSEN);
        state.setProperty("projectId", Long.toString(projectId));
        state.setProperty("defendedProjectId", Long.toString(defendedProjectId));
        state.setProperty("scheduledProjectId", Long.toString(scheduledProjectId));
        try (var out = Files.newOutputStream(Path.of(stateFile))) {
            state.store(out, "lifecycle state for the screenshot run");
        }
    }
}
