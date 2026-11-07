package pt.ua.juryflow.edition;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.edition.dto.CourseRequest;
import pt.ua.juryflow.edition.dto.CourseResponse;
import pt.ua.juryflow.edition.dto.EditionComparisonResponse;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.edition.dto.EditionResponse;

@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;
    private final EditionService editionService;
    private final EditionComparisonService comparisonService;

    public CourseController(
            CourseService courseService, EditionService editionService, EditionComparisonService comparisonService) {
        this.courseService = courseService;
        this.editionService = editionService;
        this.comparisonService = comparisonService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse create(
            @AuthenticationPrincipal AuthenticatedUser caller, @Valid @RequestBody CourseRequest request) {
        return courseService.create(caller, request);
    }

    @GetMapping
    public List<CourseResponse> list(@AuthenticationPrincipal AuthenticatedUser caller) {
        return courseService.list(caller);
    }

    @GetMapping("/{courseId}")
    public CourseResponse get(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long courseId) {
        return courseService.get(caller, courseId);
    }

    @PutMapping("/{courseId}")
    public CourseResponse update(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseRequest request) {
        return courseService.update(caller, courseId, request);
    }

    @PostMapping("/{courseId}/editions")
    @ResponseStatus(HttpStatus.CREATED)
    public EditionResponse createEdition(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long courseId,
            @Valid @RequestBody EditionRequest request) {
        return editionService.create(caller, courseId, request);
    }

    @GetMapping("/{courseId}/editions")
    public List<EditionResponse> listEditions(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long courseId) {
        return editionService.listForCourse(caller, courseId);
    }

    @GetMapping("/{courseId}/editions/comparison")
    public List<EditionComparisonResponse> compareEditions(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long courseId) {
        return comparisonService.compare(caller, courseId);
    }
}
