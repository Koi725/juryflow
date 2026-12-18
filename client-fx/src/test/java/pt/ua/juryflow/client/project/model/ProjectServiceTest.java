package pt.ua.juryflow.client.project.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.support.StubServer;

class ProjectServiceTest {

    private static String project(long id, String state) {
        return "{\"id\":" + id + ",\"editionId\":1,\"theme\":\"Theme " + id + "\",\"summary\":\"s\",\"state\":\"" + state
                + "\",\"members\":[{\"id\":5,\"fullName\":\"Ana\"}],\"supervisor\":null,\"reviewComment\":null}";
    }

    private static String error(int status, String code) {
        return "{\"status\":" + status + ",\"code\":\"" + code + "\",\"message\":\"m\"}";
    }

    @Test
    void createsAProposal() {
        try (StubServer stub = new StubServer().on("POST", "/api/projects", 201, project(7, "PROPOSED"))) {
            ProjectResponse created = new ProjectService(stub.client())
                    .createProposal(new CreateProposalRequest(1L, "Theme", "Summary", List.of(5L, 6L)));
            assertThat(created.id()).isEqualTo(7);
            assertThat(created.state()).isEqualTo(WorkflowState.PROPOSED);
            assertThat(stub.lastRequest().bodyText())
                    .contains("\"editionId\":1", "\"theme\":\"Theme\"", "\"memberIds\":[5,6]");
        }
    }

    @Test
    void mapsAlreadyInProject() {
        try (StubServer stub = new StubServer().on("POST", "/api/projects", 409, error(409, "ALREADY_IN_PROJECT"))) {
            ApiException e = catchThrowableOfType(ApiException.class, () -> new ProjectService(stub.client())
                    .createProposal(new CreateProposalRequest(1L, "Theme", "Summary", List.of(5L, 6L))));
            assertThat(e.status()).isEqualTo(409);
            assertThat(e.code()).isEqualTo("ALREADY_IN_PROJECT");
        }
    }

    @Test
    void updatesAProposalAndMapsIllegalTransition() {
        try (StubServer stub = new StubServer().on("PUT", "/api/projects/7", 200, project(7, "PROPOSED"))) {
            ProjectService service = new ProjectService(stub.client());
            assertThat(service.updateProposal(7, new ProposalRequest("T", "S", List.of(5L, 6L))).state())
                    .isEqualTo(WorkflowState.PROPOSED);
            assertThat(stub.lastRequest().bodyText()).contains("\"memberIds\":[5,6]");
        }
        try (StubServer stub = new StubServer().on("PUT", "/api/projects/7", 409, error(409, "ILLEGAL_TRANSITION"))) {
            ApiException e = catchThrowableOfType(ApiException.class,
                    () -> new ProjectService(stub.client()).updateProposal(7, new ProposalRequest("T", "S", List.of())));
            assertThat(e.code()).isEqualTo("ILLEGAL_TRANSITION");
        }
    }

    @Test
    void currentProjectIsTheFirstNotRejected() {
        String body = "[" + project(3, "REJECTED") + "," + project(2, "IN_PROGRESS") + "," + project(1, "PROPOSED") + "]";
        try (StubServer stub = new StubServer().on("GET", "/api/projects/mine", 200, body)) {
            ProjectService service = new ProjectService(stub.client());
            assertThat(service.mine()).hasSize(3);
            assertThat(service.currentProject().id()).isEqualTo(2);
        }
        try (StubServer stub = new StubServer().on("GET", "/api/projects/mine", 200, "[" + project(3, "REJECTED") + "]")) {
            assertThat(new ProjectService(stub.client()).currentProject()).isNull();
        }
        try (StubServer stub = new StubServer().on("GET", "/api/projects/mine", 200, "[]")) {
            assertThat(new ProjectService(stub.client()).currentProject()).isNull();
        }
    }

    @Test
    void readsCandidatesWithTheEdition() {
        String body = "[{\"id\":6,\"studentNumber\":\"100\",\"username\":\"bo\",\"fullName\":\"Bo\",\"email\":\"b@x.pt\",\"active\":true}]";
        try (StubServer stub = new StubServer().on("GET", "/api/projects/candidates", 200, body)) {
            List<CandidateResponse> list = new ProjectService(stub.client()).candidates(4);
            assertThat(list).extracting(CandidateResponse::fullName).containsExactly("Bo");
            assertThat(stub.lastRequest().query()).isEqualTo("editionId=4");
        }
    }

    @Test
    void listsByStates() {
        try (StubServer stub = new StubServer().on("GET", "/api/projects", 200, "[" + project(1, "PROPOSED") + "]")) {
            ProjectService service = new ProjectService(stub.client());
            service.list();
            assertThat(stub.lastRequest().query()).isNull();
            service.list(WorkflowState.PROPOSED, WorkflowState.UNDER_EVALUATION);
            assertThat(stub.lastRequest().query()).isEqualTo("states=PROPOSED%2CUNDER_EVALUATION");
        }
    }

    @Test
    void readsSupervisedGetAndEvents() {
        String supervised = "[{\"project\":" + project(2, "IN_PROGRESS") + ",\"awaitingReview\":2,\"needsDefence\":true}]";
        String events = "[{\"id\":1,\"projectId\":2,\"at\":\"2026-01-02T10:00:00Z\",\"actor\":{\"id\":9,\"fullName\":\"Prof\"},"
                + "\"action\":\"APPROVED\",\"fromState\":\"UNDER_EVALUATION\",\"toState\":\"SUPERVISOR_ASSIGNED\",\"comment\":null}]";
        try (StubServer stub = new StubServer()
                .on("GET", "/api/projects/supervised", 200, supervised)
                .on("GET", "/api/projects/2", 200, project(2, "IN_PROGRESS"))
                .on("GET", "/api/projects/2/events", 200, events)) {
            ProjectService service = new ProjectService(stub.client());
            SupervisedProjectResponse s = service.supervised().get(0);
            assertThat(s.awaitingReview()).isEqualTo(2);
            assertThat(s.needsDefence()).isTrue();
            assertThat(service.get(2).state()).isEqualTo(WorkflowState.IN_PROGRESS);
            ProjectEventResponse event = service.events(2).get(0);
            assertThat(event.toState()).isEqualTo(WorkflowState.SUPERVISOR_ASSIGNED);
            assertThat(event.actor().fullName()).isEqualTo("Prof");
        }
    }

    @Test
    void startsEvaluationAndDecides() {
        try (StubServer stub = new StubServer()
                .on("POST", "/api/projects/3/evaluation", 200, project(3, "UNDER_EVALUATION"))
                .on("POST", "/api/projects/3/decision", 200, project(3, "SUPERVISOR_ASSIGNED"))) {
            ProjectService service = new ProjectService(stub.client());
            assertThat(service.startEvaluation(3).state()).isEqualTo(WorkflowState.UNDER_EVALUATION);
            assertThat(service.decide(3, new DecisionRequest(DecisionKind.APPROVE, null, 9L)).state())
                    .isEqualTo(WorkflowState.SUPERVISOR_ASSIGNED);
            assertThat(stub.lastRequest().bodyText()).contains("\"decision\":\"APPROVE\"", "\"supervisorId\":9");
        }
    }

    @Test
    void sendsRejectionWithComment() {
        try (StubServer stub = new StubServer().on("POST", "/api/projects/3/decision", 200, project(3, "REJECTED"))) {
            new ProjectService(stub.client()).decide(3, new DecisionRequest(DecisionKind.REJECT, "Out of scope", null));
            assertThat(stub.lastRequest().bodyText()).contains("\"decision\":\"REJECT\"", "\"comment\":\"Out of scope\"");
        }
    }

    @Test
    void mapsIllegalTransitionOnDecision() {
        try (StubServer stub = new StubServer().on("POST", "/api/projects/3/decision", 409, error(409, "ILLEGAL_TRANSITION"))) {
            ApiException e = catchThrowableOfType(ApiException.class, () -> new ProjectService(stub.client())
                    .decide(3, new DecisionRequest(DecisionKind.REJECT, "No way", null)));
            assertThat(e.code()).isEqualTo("ILLEGAL_TRANSITION");
        }
    }

    @Test
    void reassignsTheSupervisor() {
        try (StubServer stub = new StubServer().on("PUT", "/api/projects/3/supervisor", 200, project(3, "IN_PROGRESS"))) {
            new ProjectService(stub.client()).reassignSupervisor(3, 11);
            assertThat(stub.lastRequest().bodyText()).isEqualTo("{\"supervisorId\":11}");
        }
    }

    @Test
    void readsMyGradeAndGradeNotAvailable() {
        try (StubServer stub = new StubServer().on("GET", "/api/projects/3/my-grade", 200,
                "{\"studentId\":5,\"finalGrade\":15.5,\"scale\":20,\"closedAt\":\"2026-02-01T10:00:00Z\"}")) {
            MyGradeResponse grade = new ProjectService(stub.client()).myGrade(3);
            assertThat(grade.finalGrade()).isEqualByComparingTo("15.5");
            assertThat(grade.scale()).isEqualTo(20);
        }
        try (StubServer stub = new StubServer().on("GET", "/api/projects/3/my-grade", 409, error(409, "GRADE_NOT_AVAILABLE"))) {
            ApiException e = catchThrowableOfType(ApiException.class, () -> new ProjectService(stub.client()).myGrade(3));
            assertThat(e.code()).isEqualTo("GRADE_NOT_AVAILABLE");
        }
    }
}
