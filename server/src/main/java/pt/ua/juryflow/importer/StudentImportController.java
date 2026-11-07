package pt.ua.juryflow.importer;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.importer.dto.ImportReport;

@RestController
@RequestMapping("/api/editions/{editionId}/students/import")
public class StudentImportController {

    private final StudentImportService importService;

    StudentImportController(StudentImportService importService) {
        this.importService = importService;
    }

    /** Multipart upload: part {@code file} (.xlsx) and query parameter {@code dryRun} (validate only). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportReport importStudents(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long editionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean dryRun) {
        return importService.importStudents(caller, editionId, file, dryRun);
    }
}
