package pt.ua.juryflow.edition;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.edition.dto.EditionResponse;

@Service
public class EditionService {

    private final CourseRepository courseRepository;
    private final EditionRepository editionRepository;

    public EditionService(CourseRepository courseRepository, EditionRepository editionRepository) {
        this.courseRepository = courseRepository;
        this.editionRepository = editionRepository;
    }

    @Transactional
    public EditionResponse create(AuthenticatedUser caller, Long courseId, EditionRequest request) {
        AccessGuard.requireAdmin(caller);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new NotFoundException("Course not found"));
        String academicYear = request.academicYear().trim();
        if (editionRepository.existsByCourseIdAndAcademicYear(courseId, academicYear)) {
            throw new ConflictException(
                    "Edition " + academicYear + " already exists for course " + course.getCode());
        }
        return EditionResponse.from(editionRepository.save(new Edition(course, academicYear)));
    }

    @Transactional(readOnly = true)
    public List<EditionResponse> listForCourse(AuthenticatedUser caller, Long courseId) {
        AccessGuard.requireAdmin(caller);
        if (!courseRepository.existsById(courseId)) {
            throw new NotFoundException("Course not found");
        }
        return editionRepository.findByCourseIdOrderByAcademicYearDesc(courseId).stream()
                .map(EditionResponse::from)
                .toList();
    }

    /** Editions the caller takes part in: a student's enrolments, or every edition for a professor. */
    @Transactional(readOnly = true)
    public List<EditionResponse> listMine(AuthenticatedUser caller) {
        List<Edition> editions = caller.isProfessor()
                ? editionRepository.findAllByOrderByAcademicYearDescIdDesc()
                : editionRepository.findOfStudent(caller.userId());
        return editions.stream().map(EditionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EditionResponse get(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireAdmin(caller);
        return EditionResponse.from(find(editionId));
    }

    /** Loads an edition or fails with 404. Callers must already have passed their own access check. */
    Edition find(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(() -> new NotFoundException("Edition not found"));
    }
}
