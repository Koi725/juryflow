package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.ua.juryflow.WorkflowIntegrationTest;
import pt.ua.juryflow.deliverable.DeliverableFileRepository;

class EditionLifecycleIT extends WorkflowIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DeliverableFileRepository deliverables;

    private static String year(String value) {
        return "{\"academicYear\":\"" + value + "\"}";
    }

    @Test
    void anAdminCorrectsTheAcademicYear() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        long edition = createEdition(admin, course, "2024/2025");

        mvc.perform(put("/api/editions/" + edition).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(year("2030/2031")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(edition))
                .andExpect(jsonPath("$.courseId").value(course))
                .andExpect(jsonPath("$.academicYear").value("2030/2031"));
        mvc.perform(get("/api/editions/" + edition).with(as(admin)))
                .andExpect(jsonPath("$.academicYear").value("2030/2031"));
        // saving the same year again is not a clash with itself
        mvc.perform(put("/api/editions/" + edition).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(year("2030/2031")))
                .andExpect(status().isOk());
    }

    @Test
    void theYearIsValidatedAndStaysUniquePerCourse() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        long first = createEdition(admin, course, "2024/2025");
        createEdition(admin, course, "2025/2026");
        long otherCourse = createCourse(admin);
        createEdition(admin, otherCourse, "2027/2028");

        mvc.perform(put("/api/editions/" + first).with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(year("2025/2026")))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/editions/" + first).with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(year("2025-2026")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("academicYear"));
        mvc.perform(put("/api/editions/" + first).with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(year(" ")))
                .andExpect(status().isBadRequest());
        // the same year in another course is fine
        mvc.perform(put("/api/editions/" + first).with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(year("2027/2028")))
                .andExpect(status().isOk());
        mvc.perform(put("/api/editions/999999999").with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(year("2029/2030")))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateAndDeleteAreAdminOnly() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        assertAdminOnly(token -> put("/api/editions/" + edition).with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(year("2031/2032")));
        assertAdminOnly(token -> delete("/api/editions/" + edition).with(as(token)));
        mvc.perform(get("/api/editions/" + edition).with(as(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void anUnusedEditionIsDeletedWithItsMilestonesAndCriteria() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        createMilestone(admin, edition, "Milestone 1", "INTERMEDIATE", "2099-03-01T23:59:00Z");
        mvc.perform(post("/api/editions/" + edition + "/criteria").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Quality\",\"weight\":100,\"scaleMin\":0,\"scaleMax\":20}"))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/editions/" + edition).with(as(admin))).andExpect(status().isNoContent());

        mvc.perform(get("/api/editions/" + edition).with(as(admin))).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from milestones where edition_id = ?", Integer.class, edition)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from criteria where edition_id = ?", Integer.class, edition)).isZero();
        mvc.perform(delete("/api/editions/" + edition).with(as(admin))).andExpect(status().isNotFound());
    }

    @Test
    void anEditionWithEnrolmentsCannotBeDeletedUntilTheyAreRemoved() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        Person student = person(newStudent());
        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[" + student.id() + "]}"))
                .andExpect(status().isOk());

        assertCode(mvc.perform(delete("/api/editions/" + edition).with(as(admin))), 409, "EDITION_NOT_EMPTY");
        mvc.perform(get("/api/editions/" + edition).with(as(admin))).andExpect(status().isOk());

        mvc.perform(delete("/api/editions/" + edition + "/students/" + student.id()).with(as(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/editions/" + edition).with(as(admin))).andExpect(status().isNoContent());
    }

    @Test
    void anEditionWithProjectsOrSubmittedFilesCannotBeDeleted() throws Exception {
        Scenario s = scenario(2);
        toInProgress(s);
        Scenario fresh = scenario(2);

        assertCode(mvc.perform(delete("/api/editions/" + s.editionId).with(as(s.admin))), 409, "EDITION_NOT_EMPTY");
        mvc.perform(get("/api/editions/" + s.editionId).with(as(s.admin))).andExpect(status().isOk());

        assertThat(deliverables.existsForEdition(s.editionId)).isTrue();
        assertThat(deliverables.existsForEdition(fresh.editionId)).isFalse();
    }

    @Test
    void aRejectedProposalAlsoKeepsTheEdition() throws Exception {
        Scenario s = scenario(2);
        s.projectId = propose(s.student(0), s.editionId, "A rejected idea", s.students.subList(1, 2));
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk());
        decide(s.supervisor, s.projectId, "REJECT", "Out of scope for this course.", null).andExpect(status().isOk());
        mvc.perform(delete("/api/editions/" + s.editionId + "/students/" + s.student(0).id()).with(as(s.admin)));

        assertCode(mvc.perform(delete("/api/editions/" + s.editionId).with(as(s.admin))), 409, "EDITION_NOT_EMPTY");
    }
}
