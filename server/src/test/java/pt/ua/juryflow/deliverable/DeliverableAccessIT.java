package pt.ua.juryflow.deliverable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import pt.ua.juryflow.WorkflowIntegrationTest;

class DeliverableAccessIT extends WorkflowIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private static final byte[] ZIP = {'P', 'K', 3, 4, 20, 0, 0, 0};

    @Test
    void membersSupervisorAndAdminCanDownloadAndEveryoneElseCannot() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        byte[] file = pdfBytes("secret report");
        String body = upload(s.student(0), s.projectId, s.milestoneOne, "../../report v1.pdf", file)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("report v1.pdf"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.sizeBytes").value(file.length))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
        assertThat((String) JsonPath.read(body, "$.sha256")).isEqualTo(sha256);

        for (String token : new String[] {s.student(0).token(), s.student(1).token(), s.supervisor.token(), s.admin}) {
            byte[] downloaded = mvc.perform(get("/api/deliverables/" + id + "/download").with(as(token)))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", "application/pdf"))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("report v1.pdf")))
                    .andReturn().getResponse().getContentAsByteArray();
            assertThat(downloaded).isEqualTo(file);
        }

        mvc.perform(get("/api/deliverables/" + id + "/download")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/deliverables/" + id + "/download").with(as(person(newStudent()).token())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/deliverables/" + id + "/download").with(as(person(newProfessor()).token())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/deliverables/999999/download").with(as(s.admin))).andExpect(status().isNotFound());
    }

    @Test
    void theListShowsOneRowPerMilestoneAndIsRestricted() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        uploadOk(s.student(0), s.projectId, s.milestoneOne);

        mvc.perform(get("/api/projects/" + s.projectId + "/deliverables").with(as(s.student(1).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].milestone.name").value("Milestone 1"))
                .andExpect(jsonPath("$[0].milestone.type").value("INTERMEDIATE"))
                .andExpect(jsonPath("$[0].submission.submittedBy.fullName").value(s.student(0).user().getFullName()))
                .andExpect(jsonPath("$[1].milestone.type").value("FINAL"))
                .andExpect(jsonPath("$[1].submission").doesNotExist());
        mvc.perform(get("/api/projects/" + s.projectId + "/deliverables").with(as(person(newStudent()).token())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + s.projectId + "/deliverables").with(as(person(newProfessor()).token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyGroupMembersCanSubmit() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);

        upload(person(newStudent()), s.projectId, s.milestoneOne, "a.pdf", pdfBytes("a")).andExpect(status().isForbidden());
        upload(new Person(s.supervisor.user(), s.supervisor.token()), s.projectId, s.milestoneOne, "a.pdf", pdfBytes("a"))
                .andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/projects/" + s.projectId + "/deliverables")
                        .file(new org.springframework.mock.web.MockMultipartFile("file", "a.pdf", "application/pdf", pdfBytes("a")))
                        .param("milestoneId", String.valueOf(s.milestoneOne)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void filesAreCheckedByTypeSignatureAndSize() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        Person student = s.student(0);

        upload(student, s.projectId, s.milestoneOne, "script.exe", pdfBytes("x")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("file"));
        upload(student, s.projectId, s.milestoneOne, "fake.pdf", "not a pdf".getBytes(StandardCharsets.US_ASCII))
                .andExpect(status().isBadRequest());
        upload(student, s.projectId, s.milestoneOne, "fake.zip", pdfBytes("a pdf named zip")).andExpect(status().isBadRequest());
        upload(student, s.projectId, s.milestoneOne, "empty.pdf", new byte[0]).andExpect(status().isBadRequest());
        upload(student, s.projectId, 999999L, "a.pdf", pdfBytes("a")).andExpect(status().isNotFound());
        upload(student, s.projectId, s.milestoneOne, "ok.zip", ZIP).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("application/zip"));

        byte[] tooBig = new byte[25 * 1024 * 1024 + 1024];
        System.arraycopy("%PDF-".getBytes(StandardCharsets.US_ASCII), 0, tooBig, 0, 5);
        upload(student, s.projectId, s.milestoneOne, "big.pdf", tooBig).andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
    }

    @Test
    void replacingAddsAVersionAndKeepsTheCommentsUntilTheSupervisorAcknowledges() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        long first = uploadOk(s.student(0), s.projectId, s.milestoneOne);

        mvc.perform(post("/api/deliverables/" + first + "/comments").with(as(s.supervisor.token()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Please detail the data model.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments.length()").value(1));

        String replaced = upload(s.student(1), s.projectId, s.milestoneOne, "v2.pdf", pdfBytes("second version"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].text").value("Please detail the data model."))
                .andReturn().getResponse().getContentAsString();
        long second = ((Number) JsonPath.read(replaced, "$.id")).longValue();
        assertThat(second).isNotEqualTo(first);

        // the old version is still stored and downloadable, but cannot be reviewed any more
        mvc.perform(get("/api/deliverables/" + first + "/download").with(as(s.supervisor.token()))).andExpect(status().isOk());
        assertCode(mvc.perform(post("/api/deliverables/" + first + "/acknowledge").with(as(s.supervisor.token()))), 409, "SUPERSEDED");
        Integer versions = jdbc.queryForObject(
                "SELECT count(*) FROM deliverables WHERE project_id = ? AND milestone_id = ?", Integer.class,
                s.projectId, s.milestoneOne);
        assertThat(versions).isEqualTo(2);

        mvc.perform(post("/api/deliverables/" + second + "/acknowledge").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
        assertCode(mvc.perform(post("/api/deliverables/" + second + "/acknowledge").with(as(s.supervisor.token()))), 409, "ALREADY_ACKNOWLEDGED");
        assertCode(upload(s.student(0), s.projectId, s.milestoneOne, "v3.pdf", pdfBytes("third")), 409, "ALREADY_ACKNOWLEDGED");
    }

    @Test
    void onlyTheSupervisorOfThisProjectReviews() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        long id = uploadOk(s.student(0), s.projectId, s.milestoneOne);
        Person other = person(newProfessor());
        String comment = "{\"text\":\"Looks fine to me.\"}";

        for (String token : new String[] {other.token(), s.student(0).token(), s.admin}) {
            mvc.perform(post("/api/deliverables/" + id + "/acknowledge").with(as(token))).andExpect(status().isForbidden());
            mvc.perform(post("/api/deliverables/" + id + "/comments").with(as(token))
                    .contentType(MediaType.APPLICATION_JSON).content(comment)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/deliverables/" + id + "/review").with(as(other.token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/deliverables/" + id + "/review").with(as(s.student(0).token()))).andExpect(status().isForbidden());
        mvc.perform(post("/api/deliverables/" + id + "/comments").with(as(s.supervisor.token()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/deliverables/" + id + "/review").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.id").value(s.projectId))
                .andExpect(jsonPath("$.milestone.name").value("Milestone 1"));
        mvc.perform(get("/api/deliverables/" + id + "/review").with(as(s.admin))).andExpect(status().isOk());
    }

    @Test
    void theSupervisorSeesWhatIsWaitingForReview() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        long id = uploadOk(s.student(0), s.projectId, s.milestoneOne);

        mvc.perform(get("/api/deliverables/awaiting-review").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].submission.id").value(id));
        mvc.perform(post("/api/deliverables/" + id + "/acknowledge").with(as(s.supervisor.token()))).andExpect(status().isOk());
        mvc.perform(get("/api/deliverables/awaiting-review").with(as(s.supervisor.token())))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/deliverables/awaiting-review").with(as(s.student(0).token()))).andExpect(status().isForbidden());
    }

    @Test
    void storedVersionsCannotBeAlteredBehindTheApplicationsBack() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        uploadOk(s.student(0), s.projectId, s.milestoneOne);

        // the database checks the size against the stored bytes
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "UPDATE deliverables SET size_bytes = size_bytes + 1 WHERE project_id = ?", s.projectId))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
}
