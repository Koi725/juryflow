package pt.ua.juryflow.edition;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.WorkflowIntegrationTest;

class EditionComparisonIT extends WorkflowIntegrationTest {

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private long courseOf(Scenario s) throws Exception {
        String body = mvc.perform(get("/api/editions/" + s.editionId).with(as(s.admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.courseId")).longValue();
    }

    private String url(long courseId) {
        return "/api/courses/" + courseId + "/editions/comparison";
    }

    @Test
    void theFiguresOfEveryEditionAreComputedAndEmptyEditionsAreIncluded() throws Exception {
        Scenario s = scenario(2);
        // different grades inside one group: finals 14 and 15
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        // a second proposal in the same edition that gets rejected
        Person other = person(newStudent());
        Person partner = person(newStudent());
        mvc.perform(post("/api/editions/" + s.editionId + "/students").with(as(s.admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[" + other.id() + "," + partner.id() + "]}"))
                .andExpect(status().isOk());
        long rejected = propose(other, s.editionId, "A rejected idea", List.of(partner));
        startEvaluation(s.supervisor, rejected).andExpect(status().isOk());
        decide(s.supervisor, rejected, "REJECT", "Out of scope for this course.", null).andExpect(status().isOk());

        long course = courseOf(s);
        long earlier = createEdition(s.admin, course, "2023/2024");
        long later = createEdition(s.admin, course, "2026/2027");

        mvc.perform(get(url(course)).with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].editionId").value(earlier))
                .andExpect(jsonPath("$[1].editionId").value(s.editionId))
                .andExpect(jsonPath("$[2].editionId").value(later))
                .andExpect(jsonPath("$[0].academicYear").value("2023/2024"))
                // the empty editions
                .andExpect(jsonPath("$[0].students").value(0))
                .andExpect(jsonPath("$[0].projects.total").value(0))
                .andExpect(jsonPath("$[0].projects.byState.GRADED").value(0))
                .andExpect(jsonPath("$[0].approvalRate").value(0))
                .andExpect(jsonPath("$[0].averageDaysToApproval").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$[0].averageFinalGrade").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$[2].gradeDistribution.length()").value(4))
                .andExpect(jsonPath("$[2].gradeDistribution[0].label").value("0–9.4"))
                .andExpect(jsonPath("$[2].gradeDistribution[3].label").value("16.5–20"))
                .andExpect(jsonPath("$[2].gradeDistribution[3].count").value(0))
                // the edition with data
                .andExpect(jsonPath("$[1].students").value(4))
                .andExpect(jsonPath("$[1].projects.total").value(2))
                .andExpect(jsonPath("$[1].projects.byState.GRADED").value(1))
                .andExpect(jsonPath("$[1].projects.byState.REJECTED").value(1))
                .andExpect(jsonPath("$[1].projects.byState.PROPOSED").value(0))
                .andExpect(jsonPath("$[1].approvalRate").value(0.5))
                .andExpect(jsonPath("$[1].averageDaysToApproval").isNumber())
                .andExpect(jsonPath("$[1].averageFinalGrade").value(14.5))
                .andExpect(jsonPath("$[1].gradeDistribution[0].count").value(0))
                .andExpect(jsonPath("$[1].gradeDistribution[1].count").value(0))
                .andExpect(jsonPath("$[1].gradeDistribution[2].label").value("13.5–16.4"))
                .andExpect(jsonPath("$[1].gradeDistribution[2].count").value(2))
                .andExpect(jsonPath("$[1].gradeDistribution[3].count").value(0));
    }

    @Test
    void aRejectedProposalDoesNotLowerTheAverageDaysToApproval() throws Exception {
        Scenario s = scenario(2);
        // approved four days after the proposal was made (the proposal is back-dated; events are written now)
        toSupervisorAssigned(s);
        jdbc.update("update projects set created_at = now() - interval '4 days' where id = ?", s.projectId);
        Person other = person(newStudent());
        Person partner = person(newStudent());
        mvc.perform(post("/api/editions/" + s.editionId + "/students").with(as(s.admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[" + other.id() + "," + partner.id() + "]}"))
                .andExpect(status().isOk());
        long rejected = propose(other, s.editionId, "A rejected idea", List.of(partner));
        startEvaluation(s.supervisor, rejected).andExpect(status().isOk());
        decide(s.supervisor, rejected, "REJECT", "Out of scope for this course.", null).andExpect(status().isOk());

        mvc.perform(get(url(courseOf(s))).with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].approvalRate").value(0.5))
                .andExpect(jsonPath("$[0].averageDaysToApproval").value(org.hamcrest.Matchers.closeTo(4.0, 0.01)));
    }

    @Test
    void theAverageDaysToApprovalIsNullWhenNothingWasApproved() throws Exception {
        Scenario s = scenario(2);
        long rejected = propose(s.student(0), s.editionId, "A rejected idea", List.of(s.student(1)));
        startEvaluation(s.supervisor, rejected).andExpect(status().isOk());
        decide(s.supervisor, rejected, "REJECT", "Out of scope for this course.", null).andExpect(status().isOk());

        mvc.perform(get(url(courseOf(s))).with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projects.byState.REJECTED").value(1))
                .andExpect(jsonPath("$[0].approvalRate").value(0))
                .andExpect(jsonPath("$[0].averageDaysToApproval").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void gradesOnTheBucketBoundariesLandInTheRightBucket() throws Exception {
        Scenario s = scenario(5);
        double[] finals = {9.4, 9.5, 13.5, 16.4, 16.5};
        toGraded(s, new double[][] {finals, finals, finals});

        mvc.perform(get(url(courseOf(s))).with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].averageFinalGrade").value(13.06))
                .andExpect(jsonPath("$[0].gradeDistribution[0].count").value(1))
                .andExpect(jsonPath("$[0].gradeDistribution[1].count").value(1))
                .andExpect(jsonPath("$[0].gradeDistribution[2].count").value(2))
                .andExpect(jsonPath("$[0].gradeDistribution[3].count").value(1));
    }

    @Test
    void anotherCoursesEditionsAreNotMixedIn() throws Exception {
        Scenario a = scenario(2);
        Scenario b = scenario(2);
        toSupervisorAssigned(a);

        mvc.perform(get(url(courseOf(b))).with(as(b.admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].editionId").value(b.editionId))
                .andExpect(jsonPath("$[0].projects.total").value(0));
    }

    @Test
    void studentsAreForbiddenAndAnonymousCallersAreUnauthorized() throws Exception {
        Scenario s = scenario(2);
        long course = courseOf(s);

        assertCode(mvc.perform(get(url(course)).with(as(s.student(0).token()))), 403, "FORBIDDEN");
        mvc.perform(get(url(course))).andExpect(status().isUnauthorized());
    }

    @Test
    void anUnknownCourseIsNotFoundAndACourseWithoutEditionsIsEmpty() throws Exception {
        String admin = adminToken();
        assertCode(mvc.perform(get(url(999_999_999L)).with(as(admin))), 404, "NOT_FOUND");

        long course = createCourse(admin);
        mvc.perform(get(url(course)).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
