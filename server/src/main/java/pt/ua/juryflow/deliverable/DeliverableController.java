package pt.ua.juryflow.deliverable;

import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.deliverable.dto.CommentRequest;
import pt.ua.juryflow.deliverable.dto.DeliverableRowResponse;
import pt.ua.juryflow.deliverable.dto.ReviewItemResponse;
import pt.ua.juryflow.deliverable.dto.SubmissionResponse;

@RestController
@RequestMapping("/api")
public class DeliverableController {

    private final DeliverableService deliverableService;

    public DeliverableController(DeliverableService deliverableService) {
        this.deliverableService = deliverableService;
    }

    @GetMapping("/projects/{projectId}/deliverables")
    public List<DeliverableRowResponse> list(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return deliverableService.listForProject(caller, projectId);
    }

    /** Multipart: parts {@code file}, {@code milestoneId}, optional {@code notes}. Resubmitting replaces the file. */
    @PostMapping(value = "/projects/{projectId}/deliverables", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionResponse submit(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @RequestParam Long milestoneId,
            @RequestParam(required = false) String notes,
            @RequestParam("file") MultipartFile file)
            throws IOException {
        return deliverableService.submit(
                caller, projectId, milestoneId, notes, new UploadedFile(file.getOriginalFilename(), file.getBytes()));
    }

    @GetMapping("/deliverables/{id}/download")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long id) {
        FileDownload file = deliverableService.download(caller, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }

    @GetMapping("/deliverables/awaiting-review")
    public List<ReviewItemResponse> awaitingReview(@AuthenticationPrincipal AuthenticatedUser caller) {
        return deliverableService.listAwaitingReview(caller);
    }

    @GetMapping("/deliverables/{id}/review")
    public ReviewItemResponse review(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long id) {
        return deliverableService.getForReview(caller, id);
    }

    @PostMapping("/deliverables/{id}/acknowledge")
    public SubmissionResponse acknowledge(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long id) {
        return deliverableService.acknowledge(caller, id);
    }

    @PostMapping("/deliverables/{id}/comments")
    public SubmissionResponse comment(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long id,
            @Valid @RequestBody CommentRequest request) {
        return deliverableService.comment(caller, id, request.text());
    }
}
