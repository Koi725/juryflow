package pt.ua.juryflow.audit;

import java.time.Instant;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.audit.dto.AdminChangeResponse;
import pt.ua.juryflow.audit.dto.LoginAuditResponse;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.web.PageResponse;

@RestController
@RequestMapping("/api/admin/audit")
public class AuditController {

    private final LoginAuditService service;
    private final AdminChangeService changeService;

    public AuditController(LoginAuditService service, AdminChangeService changeService) {
        this.service = service;
        this.changeService = changeService;
    }

    @GetMapping("/logins")
    public PageResponse<LoginAuditResponse> logins(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(caller, page, size);
    }

    @GetMapping("/changes")
    public PageResponse<AdminChangeResponse> changes(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @RequestParam(required = false) Long personId,
            @RequestParam(required = false) AdminChangeKind kind,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return changeService.list(caller, personId, kind, from, to, page, size);
    }
}
