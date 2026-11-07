package pt.ua.juryflow.minutes;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.minutes.dto.MinutesResponse;

@RestController
@RequestMapping("/api/projects/{projectId}")
public class MinutesController {

    private final MinutesService minutesService;

    public MinutesController(MinutesService minutesService) {
        this.minutesService = minutesService;
    }

    @GetMapping("/minutes")
    public MinutesResponse minutes(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return minutesService.getMinutes(caller, projectId);
    }

    @GetMapping(value = "/minutes.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        byte[] pdf = minutesService.getMinutesPdf(caller, projectId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("minutes-project-" + projectId + ".pdf").build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(pdf);
    }

    @PostMapping("/close")
    public MinutesResponse close(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return minutesService.closeProject(caller, projectId);
    }
}
