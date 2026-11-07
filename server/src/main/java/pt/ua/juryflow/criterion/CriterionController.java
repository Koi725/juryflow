package pt.ua.juryflow.criterion;

import jakarta.validation.Valid;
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
import pt.ua.juryflow.criterion.dto.CriteriaReplaceRequest;
import pt.ua.juryflow.criterion.dto.CriteriaResponse;
import pt.ua.juryflow.criterion.dto.CriterionRequest;
import pt.ua.juryflow.criterion.dto.CriterionResponse;

@RestController
@RequestMapping("/api/editions/{editionId}/criteria")
public class CriterionController {

    private final CriterionService criterionService;

    public CriterionController(CriterionService criterionService) {
        this.criterionService = criterionService;
    }

    @GetMapping
    public CriteriaResponse list(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long editionId) {
        return criterionService.list(caller, editionId);
    }

    @PutMapping
    public CriteriaResponse replaceAll(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @Valid @RequestBody CriteriaReplaceRequest request) {
        return criterionService.replaceAll(caller, editionId, request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CriterionResponse create(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @Valid @RequestBody CriterionRequest request) {
        return criterionService.create(caller, editionId, request);
    }

    @PutMapping("/{criterionId}")
    public CriterionResponse update(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @PathVariable Long criterionId,
            @Valid @RequestBody CriterionRequest request) {
        return criterionService.update(caller, editionId, criterionId, request);
    }

    @DeleteMapping("/{criterionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @PathVariable Long criterionId) {
        criterionService.delete(caller, editionId, criterionId);
    }
}
