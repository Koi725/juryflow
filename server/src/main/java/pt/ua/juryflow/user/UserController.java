package pt.ua.juryflow.user;

import jakarta.validation.Valid;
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
import pt.ua.juryflow.common.web.PageResponse;
import pt.ua.juryflow.user.dto.RegisterProfessorRequest;
import pt.ua.juryflow.user.dto.RegisterStudentRequest;
import pt.ua.juryflow.user.dto.SetAdminRequest;
import pt.ua.juryflow.user.dto.UserResponse;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserAdminService userAdminService;

    public UserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerStudent(
            @AuthenticationPrincipal AuthenticatedUser caller, @Valid @RequestBody RegisterStudentRequest request) {
        return userAdminService.registerStudent(caller, request);
    }

    @PostMapping("/professors")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createProfessor(
            @AuthenticationPrincipal AuthenticatedUser caller, @Valid @RequestBody RegisterProfessorRequest request) {
        return userAdminService.createProfessor(caller, request);
    }

    @PutMapping("/{id}/admin")
    public UserResponse setAdmin(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long id,
            @Valid @RequestBody SetAdminRequest request) {
        return userAdminService.setAdmin(caller, id, request.admin());
    }

    @GetMapping
    public PageResponse<UserResponse> list(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(name = "q", required = false) String text,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return userAdminService.list(caller, role, active, text, page, size);
    }

    @GetMapping("/{id}")
    public UserResponse get(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long id) {
        return userAdminService.get(caller, id);
    }

    @PostMapping("/{id}/deactivate")
    public UserResponse deactivate(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long id) {
        return userAdminService.deactivate(caller, id);
    }

    @PostMapping("/{id}/reactivate")
    public UserResponse reactivate(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long id) {
        return userAdminService.reactivate(caller, id);
    }
}
