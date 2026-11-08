package pt.ua.juryflow.project;

import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/** An administrator replaces the supervisor of a project that has one and has not been scheduled for its defence. */
@Service
public class SupervisorService {

    static final String ACTION = "SUPERVISOR_REASSIGNED";

    /** States with a supervisor and before DEFENCE_SCHEDULED. */
    private static final Set<WorkflowState> CHANGEABLE =
            Set.of(WorkflowState.SUPERVISOR_ASSIGNED, WorkflowState.IN_PROGRESS, WorkflowState.FINAL_SUBMITTED);

    private final ProjectAccess access;
    private final ProjectWorkflowService workflow;
    private final UserRepository userRepository;

    public SupervisorService(ProjectAccess access, ProjectWorkflowService workflow, UserRepository userRepository) {
        this.access = access;
        this.workflow = workflow;
        this.userRepository = userRepository;
    }

    @Transactional
    public ProjectResponse reassign(AuthenticatedUser caller, Long projectId, Long supervisorId) {
        AccessGuard.requireAdmin(caller);
        Project project = access.loadForUpdate(projectId);
        if (!CHANGEABLE.contains(project.getState())) {
            throw new ConflictException("SUPERVISOR_CHANGE_NOT_ALLOWED",
                    "The supervisor can only be changed while the project is " + CHANGEABLE.stream()
                            .map(Enum::name).sorted().toList() + ", not in " + project.getState());
        }
        User next = userRepository.findById(supervisorId)
                .filter(user -> user.getRole() == Role.PROFESSOR && user.isActive())
                .orElseThrow(() -> new ValidationFailedException("supervisorId", "Choose an active professor"));
        User previous = project.getSupervisor();
        if (previous != null && previous.getId().equals(next.getId())) {
            throw new ValidationFailedException("supervisorId", "This professor already supervises the project");
        }
        project.assignSupervisor(next);
        workflow.recordAction(project, userRepository.getReferenceById(caller.userId()), ACTION,
                "from " + describe(previous) + " to " + describe(next));
        return ProjectResponse.from(project);
    }

    private static String describe(User user) {
        return user == null ? "nobody" : user.getFullName() + " (#" + user.getId() + ")";
    }
}
