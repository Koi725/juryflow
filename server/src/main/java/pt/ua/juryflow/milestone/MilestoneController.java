package pt.ua.juryflow.milestone;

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
import pt.ua.juryflow.milestone.dto.MilestoneRequest;
import pt.ua.juryflow.milestone.dto.MilestoneResponse;

@RestController
@RequestMapping("/api/editions/{editionId}/milestones")
public class MilestoneController {

    private final MilestoneService milestoneService;

    public MilestoneController(MilestoneService milestoneService) {
        this.milestoneService = milestoneService;
    }

    @GetMapping
    public List<MilestoneResponse> list(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long editionId) {
        return milestoneService.list(caller, editionId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MilestoneResponse create(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @Valid @RequestBody MilestoneRequest request) {
        return milestoneService.create(caller, editionId, request);
    }

    @PutMapping("/{milestoneId}")
    public MilestoneResponse update(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @PathVariable Long milestoneId,
            @Valid @RequestBody MilestoneRequest request) {
        return milestoneService.update(caller, editionId, milestoneId, request);
    }

    @DeleteMapping("/{milestoneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @PathVariable Long milestoneId) {
        milestoneService.delete(caller, editionId, milestoneId);
    }
}
