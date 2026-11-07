package pt.ua.juryflow.grading;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.grading.dto.MyGradeResponse;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.ProjectAccess;
import pt.ua.juryflow.project.ProjectEventRepository;
import pt.ua.juryflow.project.WorkflowState;

/** Lets a student read their own final grade once the project is closed. */
@Service
public class MyGradeService {

    private static final String NOT_AVAILABLE = "GRADE_NOT_AVAILABLE";

    private final ProjectAccess access;
    private final FinalGradeRepository finalGradeRepository;
    private final ProjectEventRepository eventRepository;
    private final GradingService gradingService;

    public MyGradeService(
            ProjectAccess access,
            FinalGradeRepository finalGradeRepository,
            ProjectEventRepository eventRepository,
            GradingService gradingService) {
        this.access = access;
        this.finalGradeRepository = finalGradeRepository;
        this.eventRepository = eventRepository;
        this.gradingService = gradingService;
    }

    @Transactional(readOnly = true)
    public MyGradeResponse get(AuthenticatedUser caller, Long projectId) {
        Project project = access.load(projectId);
        ProjectAccess.require(caller.isStudent() && project.hasMember(caller.userId()),
                "Only the students of this project can see their grade");
        if (project.getState() != WorkflowState.CLOSED) {
            throw new ConflictException(NOT_AVAILABLE, "The grade is published when the project is closed");
        }
        FinalGrade own = finalGradeRepository.findByProjectId(projectId).stream()
                .filter(grade -> grade.getStudentId().equals(caller.userId()))
                .findFirst()
                .orElseThrow(() -> new ConflictException(NOT_AVAILABLE, "There is no grade for you in this project"));
        return new MyGradeResponse(
                own.getStudentId(),
                own.getFinalGrade(),
                gradingService.scale().max().intValue(),
                eventRepository.findWhenEntered(projectId, WorkflowState.CLOSED));
    }
}
