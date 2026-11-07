package pt.ua.juryflow.defence;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.defence.dto.DefenceResponse;
import pt.ua.juryflow.defence.dto.DefenceWithProjectResponse;
import pt.ua.juryflow.defence.dto.ScheduleDefenceRequest;
import pt.ua.juryflow.defence.dto.SessionRequest;
import pt.ua.juryflow.defence.dto.SessionResponse;

@RestController
@RequestMapping("/api")
public class DefenceController {

    private final DefenceService defenceService;

    public DefenceController(DefenceService defenceService) {
        this.defenceService = defenceService;
    }

    @GetMapping("/defences")
    public List<DefenceWithProjectResponse> listAll(@AuthenticationPrincipal AuthenticatedUser caller) {
        return defenceService.listAll(caller);
    }

    @GetMapping("/defences/jury")
    public List<DefenceWithProjectResponse> listMyJuries(@AuthenticationPrincipal AuthenticatedUser caller) {
        return defenceService.listJuriedBy(caller);
    }

    /** 204 No Content when no defence is scheduled yet. */
    @GetMapping("/projects/{projectId}/defence")
    public ResponseEntity<DefenceResponse> get(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        DefenceResponse defence = defenceService.getDefence(caller, projectId);
        return defence == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(defence);
    }

    @PutMapping("/projects/{projectId}/defence")
    public DefenceResponse schedule(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody ScheduleDefenceRequest request) {
        return defenceService.schedule(caller, projectId, request);
    }

    @GetMapping("/projects/{projectId}/session")
    public SessionResponse session(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return defenceService.getSession(caller, projectId);
    }

    @PutMapping("/projects/{projectId}/session")
    public SessionResponse saveSession(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody SessionRequest request) {
        return defenceService.saveSession(caller, projectId, request);
    }

    @PostMapping("/projects/{projectId}/session/close")
    public SessionResponse closeSession(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody SessionRequest request) {
        return defenceService.closeSession(caller, projectId, request);
    }
}
