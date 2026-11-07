package pt.ua.juryflow.edition;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.edition.dto.EditionResponse;
import pt.ua.juryflow.edition.dto.EnrolRequest;
import pt.ua.juryflow.edition.dto.EnrolmentResult;
import pt.ua.juryflow.user.dto.UserResponse;

@RestController
@RequestMapping("/api/editions")
public class EditionController {

    private final EditionService editionService;
    private final EnrolmentService enrolmentService;

    public EditionController(EditionService editionService, EnrolmentService enrolmentService) {
        this.editionService = editionService;
        this.enrolmentService = enrolmentService;
    }

    @GetMapping("/mine")
    public List<EditionResponse> mine(@AuthenticationPrincipal AuthenticatedUser caller) {
        return editionService.listMine(caller);
    }

    @GetMapping("/{editionId}")
    public EditionResponse get(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long editionId) {
        return editionService.get(caller, editionId);
    }

    @PutMapping("/{editionId}")
    public EditionResponse update(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @Valid @RequestBody EditionRequest request) {
        return editionService.update(caller, editionId, request);
    }

    @DeleteMapping("/{editionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long editionId) {
        editionService.delete(caller, editionId);
    }

    @GetMapping("/{editionId}/students")
    public List<UserResponse> listStudents(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long editionId) {
        return enrolmentService.listStudents(caller, editionId);
    }

    @PostMapping("/{editionId}/students")
    public EnrolmentResult enrol(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @Valid @RequestBody EnrolRequest request) {
        return enrolmentService.enrol(caller, editionId, request);
    }

    @DeleteMapping("/{editionId}/students/{studentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeStudent(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @PathVariable Long studentId) {
        enrolmentService.remove(caller, editionId, studentId);
    }
}
