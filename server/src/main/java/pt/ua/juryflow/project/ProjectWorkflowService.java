package pt.ua.juryflow.project;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.user.User;

/**
 * The single place where a project changes state. {@link #transition} checks the state machine, applies the change
 * and writes the project_event row in one transaction; other actions are recorded with {@link #recordAction}.
 */
@Service
public class ProjectWorkflowService {

    private final ProjectEventRepository eventRepository;
    private final Clock clock;

    public ProjectWorkflowService(ProjectEventRepository eventRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    /** Moves the project to {@code to} and logs it. @throws IllegalTransitionException (409) when not allowed */
    @Transactional
    public void transition(Project project, WorkflowState to, User actor, String action, String comment) {
        WorkflowState from = project.getState();
        project.moveTo(to);
        eventRepository.save(new ProjectEvent(project, actor, action, from, to, comment, clock.instant()));
    }

    /** First event of a new project: there is no previous state. */
    @Transactional
    public void recordCreation(Project project, User actor, String action) {
        eventRepository.save(new ProjectEvent(project, actor, action, null, project.getState(), null, clock.instant()));
    }

    /** History entry for something that does not change the state (a comment, an acknowledgement). */
    @Transactional
    public void recordAction(Project project, User actor, String action, String comment) {
        eventRepository.save(new ProjectEvent(project, actor, action, null, null, comment, clock.instant()));
    }
}
