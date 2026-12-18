package pt.ua.juryflow.client.project.model;

import java.util.List;
import java.util.stream.Collectors;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.Query;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;

/** Proposals, project reads, evaluation, decisions, supervisor change, own grade. Blocking calls: run them in a background task. */
public class ProjectService {

    private final ApiClient api;

    public ProjectService(ApiClient api) {
        this.api = api;
    }

    public ProjectResponse createProposal(CreateProposalRequest request) {
        return api.post("/api/projects", request, ProjectResponse.class);
    }

    /** Resubmits a proposal after "changes requested". */
    public ProjectResponse updateProposal(long projectId, ProposalRequest request) {
        return api.put("/api/projects/" + projectId, request, ProjectResponse.class);
    }

    /** The caller's projects, newest first (rejected ones stay as history). */
    public List<ProjectResponse> mine() {
        return api.getList("/api/projects/mine", ProjectResponse.class);
    }

    /** The first project that is not rejected, or null. */
    public ProjectResponse currentProject() {
        return current(mine());
    }

    public static ProjectResponse current(List<ProjectResponse> mine) {
        return mine.stream().filter(p -> p.state() != WorkflowState.REJECTED).findFirst().orElse(null);
    }

    public List<CandidateResponse> candidates(long editionId) {
        return api.getList(Query.path("/api/projects/candidates").param("editionId", editionId).build(),
                CandidateResponse.class);
    }

    /** Professor list; no states means the server default (pending proposals). */
    public List<ProjectResponse> list(WorkflowState... states) {
        String joined = states == null || states.length == 0 ? null
                : java.util.Arrays.stream(states).map(Enum::name).collect(Collectors.joining(","));
        return api.getList(Query.path("/api/projects").param("states", joined).build(), ProjectResponse.class);
    }

    public List<SupervisedProjectResponse> supervised() {
        return api.getList("/api/projects/supervised", SupervisedProjectResponse.class);
    }

    public ProjectResponse get(long id) {
        return api.get("/api/projects/" + id, ProjectResponse.class);
    }

    public List<ProjectEventResponse> events(long id) {
        return api.getList("/api/projects/" + id + "/events", ProjectEventResponse.class);
    }

    public ProjectResponse startEvaluation(long id) {
        return api.post("/api/projects/" + id + "/evaluation", null, ProjectResponse.class);
    }

    public ProjectResponse decide(long id, DecisionRequest request) {
        return api.post("/api/projects/" + id + "/decision", request, ProjectResponse.class);
    }

    public ProjectResponse reassignSupervisor(long id, long supervisorId) {
        return api.put("/api/projects/" + id + "/supervisor", new SupervisorRequest(supervisorId), ProjectResponse.class);
    }

    /** The caller's own final grade; 409 GRADE_NOT_AVAILABLE until the project is closed. */
    public MyGradeResponse myGrade(long id) {
        return api.get("/api/projects/" + id + "/my-grade", MyGradeResponse.class);
    }
}
