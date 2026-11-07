package pt.ua.juryflow.project;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.project.dto.CandidateResponse;
import pt.ua.juryflow.project.dto.CreateProposalRequest;
import pt.ua.juryflow.project.dto.DecisionRequest;
import pt.ua.juryflow.project.dto.ProjectEventResponse;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.project.dto.SupervisorRequest;
import pt.ua.juryflow.project.dto.ProposalRequest;
import pt.ua.juryflow.project.dto.SupervisedProjectResponse;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final SupervisorService supervisorService;

    private final ProjectService projectService;
    private final ProposalReviewService reviewService;

    public ProjectController(
            ProjectService projectService, ProposalReviewService reviewService, SupervisorService supervisorService) {
        this.supervisorService = supervisorService;
        this.projectService = projectService;
        this.reviewService = reviewService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(
            @AuthenticationPrincipal AuthenticatedUser caller, @Valid @RequestBody CreateProposalRequest request) {
        return projectService.createProposal(caller, request);
    }

    @GetMapping
    public List<ProjectResponse> listByStates(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @RequestParam(required = false) List<WorkflowState> states) {
        return projectService.listByStates(caller, states);
    }

    @GetMapping("/mine")
    public List<ProjectResponse> mine(@AuthenticationPrincipal AuthenticatedUser caller) {
        return projectService.listMine(caller);
    }

    @GetMapping("/supervised")
    public List<SupervisedProjectResponse> supervised(@AuthenticationPrincipal AuthenticatedUser caller) {
        return projectService.listSupervised(caller);
    }

    @GetMapping("/candidates")
    public List<CandidateResponse> candidates(
            @AuthenticationPrincipal AuthenticatedUser caller, @RequestParam Long editionId) {
        return projectService.listCandidates(caller, editionId);
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return projectService.get(caller, projectId);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse resubmit(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody ProposalRequest request) {
        return projectService.resubmitProposal(caller, projectId, request);
    }

    @GetMapping("/{projectId}/events")
    public List<ProjectEventResponse> events(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return projectService.history(caller, projectId);
    }

    @PutMapping("/{projectId}/supervisor")
    public ProjectResponse reassignSupervisor(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody SupervisorRequest request) {
        return supervisorService.reassign(caller, projectId, request.supervisorId());
    }

    @PostMapping("/{projectId}/evaluation")
    public ProjectResponse startEvaluation(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return reviewService.startEvaluation(caller, projectId);
    }

    @PostMapping("/{projectId}/decision")
    public ProjectResponse decide(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody DecisionRequest request) {
        return reviewService.decide(caller, projectId, request);
    }
}
