package pt.ua.juryflow.criterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

class CriterionLockIT extends WorkflowIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private static String criterionJson(String name, int weight) {
        return "{\"name\":\"" + name + "\",\"weight\":" + weight + ",\"scaleMin\":0,\"scaleMax\":20}";
    }

    private void assertEverythingLocked(Scenario s) throws Exception {
        long criterion = s.criteria.get(0);
        String base = "/api/editions/" + s.editionId + "/criteria";

        assertCode(mvc.perform(put(base + "/" + criterion).with(as(s.admin))
                .contentType(MediaType.APPLICATION_JSON).content(criterionJson("Report quality", 30))), 409, "CRITERIA_LOCKED");
        assertCode(mvc.perform(delete(base + "/" + criterion).with(as(s.admin))), 409, "CRITERIA_LOCKED");
        assertCode(mvc.perform(post(base).with(as(s.admin))
                .contentType(MediaType.APPLICATION_JSON).content(criterionJson("Extra", 10))), 409, "CRITERIA_LOCKED");
        assertCode(mvc.perform(put(base).with(as(s.admin)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"criteria\":[" + criterionJson("Only", 100) + "]}")), 409, "CRITERIA_LOCKED");
    }

    @Test
    void criteriaAreEditableUntilTheFirstSheetIsSubmitted() throws Exception {
        Scenario s = scenario(2);
        toDefended(s);

        mvc.perform(get("/api/editions/" + s.editionId + "/criteria").with(as(s.admin)))
                .andExpect(jsonPath("$.locked").value(false));
        // saving draft scores does not lock; only a submitted sheet does
        mvc.perform(put("/api/editions/" + s.editionId + "/criteria/" + s.criteria.get(0)).with(as(s.admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterionJson("Report quality (edited)", 30)))
                .andExpect(status().isOk());

        submitScores(s.jury.get(0), s.projectId, flatScores(s, 15, 12)).andExpect(status().isOk());

        mvc.perform(get("/api/editions/" + s.editionId + "/criteria").with(as(s.admin)))
                .andExpect(jsonPath("$.locked").value(true))
                .andExpect(jsonPath("$.complete").value(true));
        assertEverythingLocked(s);
    }

    @Test
    void theLockStaysAfterTheProjectIsGradedAndOnlyCoversItsOwnEdition() throws Exception {
        Scenario graded = scenario(2);
        toGraded(graded, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        assertEverythingLocked(graded);

        Scenario other = scenario(2);
        mvc.perform(put("/api/editions/" + other.editionId + "/criteria/" + other.criteria.get(0)).with(as(other.admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterionJson("Report quality", 30)))
                .andExpect(status().isOk());
    }

    @Test
    void theMinutesKeepTheirCriteriaAfterAnAttemptedChange() throws Exception {
        Scenario s = scenario(2);
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        String before = mvc.perform(get("/api/projects/" + s.projectId + "/minutes").with(as(s.supervisor.token())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEverythingLocked(s);

        String after = mvc.perform(get("/api/projects/" + s.projectId + "/minutes").with(as(s.supervisor.token())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(after).isEqualTo(before);
    }

    @Test
    void theDatabaseRefusesDirectChangesToLockedCriteria() throws Exception {
        Scenario s = scenario(2);
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        long criterion = s.criteria.get(0);

        assertThatThrownBy(() -> jdbc.update("update criteria set weight = 31 where id = ?", criterion))
                .hasMessageContaining("locked");
        assertThatThrownBy(() -> jdbc.update("delete from criteria where id = ?", criterion))
                .hasMessageContaining("locked");
        assertThatThrownBy(() -> jdbc.update(
                "insert into criteria (edition_id, name, weight, scale_min, scale_max, position) values (?, 'Late', 1, 0, 20, 9)",
                s.editionId)).hasMessageContaining("locked");
    }
}
