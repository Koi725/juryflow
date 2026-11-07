package pt.ua.juryflow.grading;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import pt.ua.juryflow.WorkflowIntegrationTest;

class MyGradeIT extends WorkflowIntegrationTest {

    private String url(long projectId) {
        return "/api/projects/" + projectId + "/my-grade";
    }

    private void close(Scenario s) throws Exception {
        mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.jury.get(0).token())))
                .andExpect(status().isOk());
    }

    @Test
    void eachStudentSeesOnlyTheirOwnGradeAfterTheProjectIsClosed() throws Exception {
        Scenario s = scenario(2);
        // finals 14 and 15 inside one group
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        close(s);

        mvc.perform(get(url(s.projectId)).with(as(s.student(0).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(s.student(0).id()))
                .andExpect(jsonPath("$.finalGrade").value(14))
                .andExpect(jsonPath("$.scale").value(20))
                .andExpect(jsonPath("$.closedAt").isString())
                // nothing else: no other student, no jury breakdown
                .andExpect(jsonPath("$.length()").value(4));
        mvc.perform(get(url(s.projectId)).with(as(s.student(1).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(s.student(1).id()))
                .andExpect(jsonPath("$.finalGrade").value(15));
    }

    @Test
    void theGradeIsNotAvailableUntilTheProjectIsClosed() throws Exception {
        Scenario s = scenario(2);
        toDefended(s);
        assertCode(mvc.perform(get(url(s.projectId)).with(as(s.student(0).token()))), 409, "GRADE_NOT_AVAILABLE");

        for (int i = 0; i < s.jury.size(); i++) {
            submitScores(s.jury.get(i), s.projectId, flatScores(s, 15, 15)).andExpect(status().isOk());
        }
        // GRADED is still not CLOSED
        assertCode(mvc.perform(get(url(s.projectId)).with(as(s.student(0).token()))), 409, "GRADE_NOT_AVAILABLE");

        close(s);
        mvc.perform(get(url(s.projectId)).with(as(s.student(0).token()))).andExpect(status().isOk());
    }

    @Test
    void onlyMembersOfTheProjectMayAsk() throws Exception {
        Scenario s = scenario(2);
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        close(s);

        Person outsider = person(newStudent());
        assertCode(mvc.perform(get(url(s.projectId)).with(as(outsider.token()))), 403, "FORBIDDEN");
        assertCode(mvc.perform(get(url(s.projectId)).with(as(s.supervisor.token()))), 403, "FORBIDDEN");
        assertCode(mvc.perform(get(url(s.projectId)).with(as(s.jury.get(0).token()))), 403, "FORBIDDEN");
        assertCode(mvc.perform(get(url(s.projectId)).with(as(s.admin))), 403, "FORBIDDEN");
        mvc.perform(get(url(s.projectId))).andExpect(status().isUnauthorized());
    }

    @Test
    void anUnknownProjectIsNotFound() throws Exception {
        assertCode(mvc.perform(get(url(999_999_999L)).with(as(studentToken()))), 404, "NOT_FOUND");
    }
}
