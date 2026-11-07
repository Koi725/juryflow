package pt.ua.juryflow.user;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.user.dto.UserResponse;

@RestController
@RequestMapping("/api/professors")
public class ProfessorController {

    private final UserAdminService userAdminService;

    public ProfessorController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    public List<UserResponse> list(@AuthenticationPrincipal AuthenticatedUser caller) {
        return userAdminService.listProfessors(caller);
    }
}
