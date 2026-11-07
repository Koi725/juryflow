package pt.ua.juryflow.audit;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.audit.dto.LoginAuditResponse;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.web.PageResponse;

@RestController
@RequestMapping("/api/admin/audit")
public class AuditController {

    private final LoginAuditService service;

    public AuditController(LoginAuditService service) {
        this.service = service;
    }

    @GetMapping("/logins")
    public PageResponse<LoginAuditResponse> logins(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(caller, page, size);
    }
}
