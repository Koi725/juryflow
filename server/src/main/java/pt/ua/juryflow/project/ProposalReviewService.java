package pt.ua.juryflow.project;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.project.dto.DecisionRequest;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.project.dto.ProposalDecisionKind;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/** Evaluation of proposals by professors: start, then approve (with supervisor), reject or ask for changes. */
@Service
public class ProposalReviewService {

    static final int COMMENT_MIN = 5;
    static final int COMMENT_MAX = 1000;

    private final ProjectAccess access;
    private final ProjectWorkflowService workflow;
    private final UserRepository userRepository;

    public ProposalReviewService(ProjectAccess access, ProjectWorkflowService workflow, UserRepository userRepository) {
        this.access = access;
        this.workflow = workflow;
        this.userRepository = userRepository;
    }

    @Transactional
    public ProjectResponse startEvaluation(AuthenticatedUser caller, Long projectId) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canEvaluate(access.relationsOf(caller, project)), "Only professors can evaluate");
        workflow.transition(project, WorkflowState.UNDER_EVALUATION, actor(caller), "Started evaluation", null);
        return ProjectResponse.from(project);
    }

    @Transactional
    public ProjectResponse decide(AuthenticatedUser caller, Long projectId, DecisionRequest request) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canEvaluate(access.relationsOf(caller, project)), "Only professors can evaluate");

        String comment = request.comment() == null ? "" : request.comment().trim();
        User supervisor = validateDecision(request, comment);
        ProjectWorkflow.requireTransition(project.getState(), request.decision().target());

        User actor = actor(caller);
        String note = comment.isEmpty() ? null : comment;
        switch (request.decision()) {
            case APPROVE -> {
                workflow.transition(project, WorkflowState.APPROVED, actor, "Approved proposal", note);
                project.assignSupervisor(supervisor);
                workflow.transition(project, WorkflowState.SUPERVISOR_ASSIGNED, actor,
                        "Assigned supervisor " + supervisor.getFullName(), null);
            }
            case REJECT -> {
                project.recordReviewComment(note);
                project.releaseStudents();
                workflow.transition(project, WorkflowState.REJECTED, actor, "Rejected proposal", note);
            }
            case REQUEST_CHANGES -> {
                project.recordReviewComment(note);
                workflow.transition(project, WorkflowState.CHANGES_REQUESTED, actor, "Requested changes", note);
            }
        }
        return ProjectResponse.from(project);
    }

    /** Returns the supervisor for an approval, or null for the other decisions. */
    private User validateDecision(DecisionRequest request, String comment) {
        if (comment.length() > COMMENT_MAX) {
            throw new ValidationFailedException("comment", "At most " + COMMENT_MAX + " characters");
        }
        if (request.decision() != ProposalDecisionKind.APPROVE) {
            if (comment.length() < COMMENT_MIN) {
                throw new ValidationFailedException(
                        "comment", "Explain the decision in " + COMMENT_MIN + " to " + COMMENT_MAX + " characters");
            }
            return null;
        }
        if (request.supervisorId() == null) {
            throw new ValidationFailedException("supervisorId", "Choose the supervisor");
        }
        return userRepository.findById(request.supervisorId())
                .filter(user -> user.getRole() == Role.PROFESSOR && user.isActive())
                .orElseThrow(() -> new ValidationFailedException("supervisorId", "Choose an active professor"));
    }

    private User actor(AuthenticatedUser caller) {
        return userRepository.getReferenceById(caller.userId());
    }
}
