package pt.ua.juryflow.minutes;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.defence.Defence;
import pt.ua.juryflow.defence.DefenceRepository;
import pt.ua.juryflow.defence.DefenceService;
import pt.ua.juryflow.defence.dto.SessionResponse;
import pt.ua.juryflow.grading.GradingService;
import pt.ua.juryflow.minutes.dto.MinutesResponse;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.ProjectAccess;
import pt.ua.juryflow.project.ProjectPolicy;
import pt.ua.juryflow.project.ProjectWorkflowService;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.UserRepository;
import pt.ua.juryflow.user.dto.PersonRef;

/** The jury minutes of a defence, as data and as a PDF, and the closing of a graded project. */
@Service
public class MinutesService {

    private final ProjectAccess access;
    private final ProjectWorkflowService workflow;
    private final DefenceRepository defenceRepository;
    private final DefenceService defenceService;
    private final GradingService gradingService;
    private final UserRepository userRepository;
    private final PdfMinutesRenderer renderer;

    public MinutesService(
            ProjectAccess access,
            ProjectWorkflowService workflow,
            DefenceRepository defenceRepository,
            DefenceService defenceService,
            GradingService gradingService,
            UserRepository userRepository,
            PdfMinutesRenderer renderer) {
        this.access = access;
        this.workflow = workflow;
        this.defenceRepository = defenceRepository;
        this.defenceService = defenceService;
        this.gradingService = gradingService;
        this.userRepository = userRepository;
        this.renderer = renderer;
    }

    @Transactional(readOnly = true)
    public MinutesResponse getMinutes(AuthenticatedUser caller, Long projectId) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canReadDefenceRecord(access.relationsOf(caller, project)),
                "Only the jury, the supervisor or an administrator can see the minutes");
        return build(caller, project);
    }

    @Transactional(readOnly = true)
    public byte[] getMinutesPdf(AuthenticatedUser caller, Long projectId) {
        return renderer.render(getMinutes(caller, projectId));
    }

    /** Jury or administrator: GRADED becomes CLOSED. */
    @Transactional
    public MinutesResponse closeProject(AuthenticatedUser caller, Long projectId) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canClose(access.relationsOf(caller, project)),
                "Only the jury or an administrator can close the project");
        workflow.transition(project, WorkflowState.CLOSED, userRepository.getReferenceById(caller.userId()),
                "Closed project", null);
        return build(caller, project);
    }

    private MinutesResponse build(AuthenticatedUser caller, Project project) {
        Defence defence = defenceRepository.findByProjectId(project.getId()).orElse(null);
        if (!project.getState().hasDefenceTakenPlace() || defence == null) {
            throw new ConflictException("MINUTES_NOT_AVAILABLE", "The minutes are available after the defence session");
        }
        SessionResponse session = defenceService.getSession(caller, project.getId());
        List<PersonRef> jury = defence.getJury().stream().map(PersonRef::from).toList();
        return new MinutesResponse(
                project.getId(),
                project.getState(),
                project.getTheme(),
                project.getEdition().getCourse().getName(),
                project.getEdition().getAcademicYear(),
                defence.getStartsAt(),
                defence.getRoom(),
                defence.getDurationMin(),
                project.getSupervisor() == null ? null : PersonRef.from(project.getSupervisor()),
                jury,
                project.getStudents().stream()
                        .map(s -> new MinutesResponse.StudentLine(s.getId(), s.getFullName(), s.getStudentNumber()))
                        .toList(),
                session.attendance(),
                session.times(),
                session.behaviour(),
                gradingService.criterionSummary(project, defence),
                gradingService.finalsForMinutes(project, defence),
                gradingService.scale().max(),
                project.getState() == WorkflowState.GRADED || project.getState() == WorkflowState.CLOSED);
    }
}
