package pt.ua.juryflow.defence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import pt.ua.juryflow.WorkflowIntegrationTest;

/** Two simultaneous requests that would book the same jury members: exactly one may win. */
class DefenceSchedulingConcurrencyIT extends WorkflowIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    /** A second group of the same edition, taken to FINAL_SUBMITTED under the same supervisor. */
    private long secondProject(Scenario s) throws Exception {
        Person first = person(newStudent());
        Person second = person(newStudent());
        mvc.perform(post("/api/editions/" + s.editionId + "/students").with(as(s.admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[" + first.id() + "," + second.id() + "]}"))
                .andExpect(status().isOk());
        long project = propose(first, s.editionId, "Second group idea", List.of(second));
        startEvaluation(s.supervisor, project).andExpect(status().isOk());
        decide(s.supervisor, project, "APPROVE", "Good scope.", s.supervisor.id()).andExpect(status().isOk());
        uploadOk(first, project, s.milestoneOne);
        uploadOk(first, project, s.finalMilestone);
        return project;
    }

    private List<MvcResult> race(Scenario s, long projectA, String timeA, long projectB, String timeB) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<MvcResult>> futures = new ArrayList<>();
            for (Object[] request : new Object[][] {{projectA, timeA}, {projectB, timeB}}) {
                Callable<MvcResult> call = () -> {
                    ready.countDown();
                    go.await();
                    return schedule(s.supervisor, (Long) request[0], DEFENCE_DATE, (String) request[1], ids(s.jury))
                            .andReturn();
                };
                futures.add(pool.submit(call));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<MvcResult> results = new ArrayList<>();
            for (Future<MvcResult> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private void assertExactlyOneWon(List<MvcResult> results, long projectA, long projectB) throws Exception {
        List<Integer> statuses = results.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(statuses).containsExactly(200, 409);
        MvcResult loser = results.stream().filter(r -> r.getResponse().getStatus() == 409).findFirst().orElseThrow();
        assertThat((String) JsonPath.read(loser.getResponse().getContentAsString(), "$.code")).isEqualTo("JURY_DOUBLE_BOOKED");

        Integer defences = jdbc.queryForObject(
                "select count(*) from defences where project_id in (?, ?)", Integer.class, projectA, projectB);
        assertThat(defences).isEqualTo(1);
        Integer scheduled = jdbc.queryForObject(
                "select count(*) from projects where id in (?, ?) and state = 'DEFENCE_SCHEDULED'",
                Integer.class, projectA, projectB);
        assertThat(scheduled).isEqualTo(1);
    }

    @Test
    void twoRequestsForTheSameSlotAndJuryLeaveExactlyOneDefence() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);
        long other = secondProject(s);

        assertExactlyOneWon(race(s, s.projectId, "10:00", other, "10:00"), s.projectId, other);
    }

    @Test
    void overlappingSlotsAreEnoughToClash() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);
        long other = secondProject(s);

        // 10:00 to 10:45 and 10:30 to 11:15 overlap
        assertExactlyOneWon(race(s, s.projectId, "10:00", other, "10:30"), s.projectId, other);
    }
}
