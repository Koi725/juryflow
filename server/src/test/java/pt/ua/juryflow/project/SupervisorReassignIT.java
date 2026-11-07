package pt.ua.juryflow.project;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import pt.ua.juryflow.WorkflowIntegrationTest;
import pt.ua.juryflow.user.User;

class SupervisorReassignIT extends WorkflowIntegrationTest {

    private interface Step {
        void to(Scenario s) throws Exception;
    }

    private ResultActions reassign(String token, long projectId, String body) throws Exception {
        return mvc.perform(put("/api/projects/" + projectId + "/supervisor").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions reassign(String token, long projectId, long supervisorId) throws Exception {
        return reassign(token, projectId, "{\"supervisorId\":" + supervisorId + "}");
    }

    private void expectNotAllowed(Step toState) throws Exception {
        Scenario s = scenario(2);
        toState.to(s);
        String before = mvc.perform(get("/api/projects/" + s.projectId).with(as(s.admin)))
                .andReturn().getResponse().getContentAsString();
        Person other = person(newProfessor());
        assertCode(reassign(s.admin, s.projectId, other.id()), 409, "SUPERVISOR_CHANGE_NOT_ALLOWED");
        String after = mvc.perform(get("/api/projects/" + s.projectId).with(as(s.admin)))
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(after).isEqualTo(before);
    }

    @Test
    void anAdminReplacesTheSupervisorInEveryStateBeforeTheDefenceIsScheduled() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        Person second = person(newProfessor());
        Person third = person(newProfessor());

        reassign(s.admin, s.projectId, second.id())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supervisor.id").value(second.id()))
                .andExpect(jsonPath("$.state").value("SUPERVISOR_ASSIGNED"));

        uploadOk(s.student(0), s.projectId, s.milestoneOne);
        reassign(s.admin, s.projectId, third.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("IN_PROGRESS"));

        uploadOk(s.student(0), s.projectId, s.finalMilestone);
        reassign(s.admin, s.projectId, second.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("FINAL_SUBMITTED"))
                .andExpect(jsonPath("$.supervisor.id").value(second.id()));
    }

    @Test
    void theChangeIsInTheHistoryWithTheOldAndTheNewSupervisor() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        Person next = person(newProfessor());

        reassign(s.admin, s.projectId, next.id()).andExpect(status().isOk());

        mvc.perform(get("/api/projects/" + s.projectId + "/events").with(as(s.student(0).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("SUPERVISOR_REASSIGNED"))
                .andExpect(jsonPath("$[0].comment").value(
                        "from " + s.supervisor.user().getFullName() + " (#" + s.supervisor.id() + ") to "
                                + next.user().getFullName() + " (#" + next.id() + ")"))
                .andExpect(jsonPath("$[0].fromState").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$[0].toState").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void reviewRightsMoveToTheNewSupervisor() throws Exception {
        Scenario s = scenario(2);
        toInProgress(s);
        Person next = person(newProfessor());
        reassign(s.admin, s.projectId, next.id()).andExpect(status().isOk());

        mvc.perform(get("/api/deliverables/awaiting-review").with(as(next.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.project.id==" + s.projectId + ")]").isNotEmpty());
        mvc.perform(get("/api/deliverables/awaiting-review").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.project.id==" + s.projectId + ")]").isEmpty());
    }

    @Test
    void onlyAdminsAreAllowed() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        Person next = person(newProfessor());

        mvc.perform(put("/api/projects/" + s.projectId + "/supervisor").contentType(MediaType.APPLICATION_JSON)
                .content("{\"supervisorId\":" + next.id() + "}")).andExpect(status().isUnauthorized());
        assertCode(reassign(s.supervisor.token(), s.projectId, next.id()), 403, "FORBIDDEN");
        assertCode(reassign(s.student(0).token(), s.projectId, next.id()), 403, "FORBIDDEN");
        assertCode(reassign(s.jury.get(0).token(), s.projectId, next.id()), 403, "FORBIDDEN");
        mvc.perform(get("/api/projects/" + s.projectId).with(as(s.admin)))
                .andExpect(jsonPath("$.supervisor.id").value(s.supervisor.id()));
    }

    @Test
    void theTargetMustBeAnActiveProfessor() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);
        User gone = newProfessor();
        gone.deactivate();
        userRepository.save(gone);

        reassign(s.admin, s.projectId, gone.getId()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("supervisorId"));
        reassign(s.admin, s.projectId, s.student(1).id()).andExpect(status().isBadRequest());
        reassign(s.admin, s.projectId, 999_999_999L).andExpect(status().isBadRequest());
        reassign(s.admin, s.projectId, s.supervisor.id()).andExpect(status().isBadRequest());
        reassign(s.admin, s.projectId, "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void anUnknownProjectIsNotFound() throws Exception {
        assertCode(reassign(adminToken(), 999_999_999L, 1L), 404, "NOT_FOUND");
    }

    @Test
    void notBeforeASupervisorExists() throws Exception {
        expectNotAllowed(s -> s.projectId = propose(s.student(0), s.editionId, "An idea to review", s.students.subList(1, 2)));
    }

    @Test
    void notOnceTheDefenceIsScheduled() throws Exception {
        expectNotAllowed(this::toDefenceScheduledQuietly);
    }

    @Test
    void notAfterTheDefence() throws Exception {
        expectNotAllowed(s -> {
            toDefended(s);
        });
    }

    @Test
    void notWhenGradedOrClosed() throws Exception {
        expectNotAllowed(s -> toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}}));
        expectNotAllowed(s -> {
            toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .post("/api/projects/" + s.projectId + "/close").with(as(s.jury.get(0).token())))
                    .andExpect(status().isOk());
        });
    }

    private void toDefenceScheduledQuietly(Scenario s) throws Exception {
        toDefenceScheduled(s);
    }
}
