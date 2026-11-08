package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import pt.ua.juryflow.WorkflowIntegrationTest;

/**
 * Supervisor reassignment and defence scheduling take the same project row lock, so they run one after the other:
 * a defence is never scheduled with the supervisor changing under it.
 */
class SupervisorSchedulingRaceIT extends WorkflowIntegrationTest {

    private static final int ROUNDS = 8;

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private TransactionTemplate transactions;

    private MvcResult reassign(String admin, long projectId, long supervisorId) throws Exception {
        return mvc.perform(put("/api/projects/" + projectId + "/supervisor").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"supervisorId\":" + supervisorId + "}")).andReturn();
    }

    private MvcResult scheduleAsAdmin(Scenario s) throws Exception {
        return schedule(new Person(null, s.admin), s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)).andReturn();
    }

    private List<MvcResult> race(Callable<MvcResult> first, Callable<MvcResult> second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<MvcResult>> futures = new ArrayList<>();
            for (Callable<MvcResult> call : List.of(first, second)) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return call.call();
                }));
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

    @Test
    void aReassignmentRacingASchedulingRequestLeavesAConsistentProject() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Scenario s = scenario(2);
            toFinalSubmitted(s);
            Person next = person(newProfessor());

            List<MvcResult> results = race(() -> reassign(s.admin, s.projectId, next.id()), () -> scheduleAsAdmin(s));
            MvcResult reassignment = results.get(0);
            MvcResult scheduling = results.get(1);

            // the administrator can always schedule, so the project ends up scheduled
            assertThat(scheduling.getResponse().getStatus()).as("round %d scheduling", round).isEqualTo(200);
            assertThat(jdbc.queryForObject("select state from projects where id = ?", String.class, s.projectId))
                    .isEqualTo("DEFENCE_SCHEDULED");
            Long supervisor = jdbc.queryForObject("select supervisor_id from projects where id = ?", Long.class, s.projectId);
            List<String> history = jdbc.queryForList(
                    "select action from project_events where project_id = ? order by id", String.class, s.projectId);
            int reassigned = history.indexOf(SupervisorService.ACTION);
            int scheduled = history.indexOf("Scheduled defence");
            assertThat(scheduled).as("round %d: the defence was scheduled once", round).isGreaterThanOrEqualTo(0);

            if (reassignment.getResponse().getStatus() == 200) {
                // the reassignment came first: it is in the history before the scheduling, and it stuck
                assertThat(reassigned).as("round %d: reassignment event", round).isGreaterThanOrEqualTo(0)
                        .isLessThan(scheduled);
                assertThat(supervisor).isEqualTo(next.id());
            } else {
                // the scheduling came first: the reassignment is refused and nothing changed
                assertThat(reassignment.getResponse().getStatus()).isEqualTo(409);
                assertThat((String) JsonPath.read(reassignment.getResponse().getContentAsString(), "$.code"))
                        .isEqualTo("SUPERVISOR_CHANGE_NOT_ALLOWED");
                assertThat(reassigned).as("round %d: no reassignment event", round).isEqualTo(-1);
                assertThat(supervisor).isEqualTo(s.supervisor.id());
            }
        }
    }

    /** Runs the request in another thread while this one holds the project row lock; it must wait for the lock. */
    private void assertWaitsForTheProjectLock(long projectId, Callable<MvcResult> request) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<MvcResult> waiting = transactions.execute(status -> {
                projectRepository.lockById(projectId).orElseThrow();
                Future<MvcResult> future = pool.submit(request);
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(future.isDone()).as("the request waits while the project is locked").isFalse();
                return future;
            });
            // the lock is released with the transaction; now the request can finish
            MvcResult result = waiting.get(30, TimeUnit.SECONDS);
            assertThat(result.getResponse().getStatus()).isEqualTo(200);
        } catch (TimeoutException e) {
            throw new AssertionError("the request did not finish after the lock was released", e);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void aReassignmentWaitsForTheProjectLock() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);
        Person next = person(newProfessor());

        assertWaitsForTheProjectLock(s.projectId, () -> reassign(s.admin, s.projectId, next.id()));
    }

    @Test
    void aSchedulingRequestWaitsForTheProjectLock() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);

        assertWaitsForTheProjectLock(s.projectId, () -> scheduleAsAdmin(s));
    }
}
