package pt.ua.juryflow.edition;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.CourseRequest;
import pt.ua.juryflow.edition.dto.CourseResponse;

@Service
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Transactional
    public CourseResponse create(AuthenticatedUser caller, CourseRequest request) {
        AccessGuard.requireAdmin(caller);
        String code = request.code().trim();
        if (courseRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Course code '" + code + "' already exists");
        }
        return CourseResponse.from(courseRepository.save(new Course(code, request.name())));
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> list(AuthenticatedUser caller) {
        AccessGuard.requireAdmin(caller);
        return courseRepository.findAll(Sort.by("code")).stream().map(CourseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CourseResponse get(AuthenticatedUser caller, Long courseId) {
        AccessGuard.requireAdmin(caller);
        return CourseResponse.from(find(courseId));
    }

    @Transactional
    public CourseResponse update(AuthenticatedUser caller, Long courseId, CourseRequest request) {
        AccessGuard.requireAdmin(caller);
        Course course = find(courseId);
        String code = request.code().trim();
        if (courseRepository.existsByCodeIgnoreCaseAndIdNot(code, courseId)) {
            throw new ConflictException("Course code '" + code + "' already exists");
        }
        course.update(code, request.name());
        return CourseResponse.from(course);
    }

    Course find(Long courseId) {
        return courseRepository.findById(courseId).orElseThrow(() -> new NotFoundException("Course not found"));
    }
}
