package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.ua.juryflow.WorkflowIntegrationTest;

/** The project history and the final-grade snapshot cannot be changed even by direct database access. */
class HistoryImmutabilityIT extends WorkflowIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void projectEventsAreAppendOnly() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        Long eventId = jdbc.queryForObject(
                "select min(id) from project_events where project_id = ?", Long.class, s.projectId);
        assertThat(eventId).isNotNull();

        assertThatThrownBy(() -> jdbc.update("update project_events set action = 'edited' where id = ?", eventId))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("delete from project_events where id = ?", eventId))
                .hasMessageContaining("append-only");
        assertThat(jdbc.queryForObject(
                "select count(*) from project_events where project_id = ? and id = ?", Integer.class, s.projectId, eventId))
                .isEqualTo(1);
    }

    @Test
    void finalGradesAndTheirMemberGradesAreImmutable() throws Exception {
        Scenario s = scenario(2);
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
        Long finalGradeId = jdbc.queryForObject(
                "select min(id) from final_grades where project_id = ?", Long.class, s.projectId);

        assertThatThrownBy(() -> jdbc.update("update final_grades set final_grade = 20 where id = ?", finalGradeId))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("delete from final_grades where id = ?", finalGradeId))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update(
                "update final_grade_members set member_grade = 20 where final_grade_id = ?", finalGradeId))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update(
                "delete from final_grade_members where final_grade_id = ?", finalGradeId))
                .hasMessageContaining("append-only");
    }
}
