package pt.ua.juryflow.grading;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.grading.dto.FinalGradeResponse;
import pt.ua.juryflow.grading.dto.GradingSheetResponse;
import pt.ua.juryflow.grading.dto.MyGradeResponse;
import pt.ua.juryflow.grading.dto.ScoresRequest;

@RestController
@RequestMapping("/api/projects/{projectId}")
public class GradingController {

    private final GradingService gradingService;
    private final MyGradeService myGradeService;

    public GradingController(GradingService gradingService, MyGradeService myGradeService) {
        this.gradingService = gradingService;
        this.myGradeService = myGradeService;
    }

    @GetMapping("/my-grade")
    public MyGradeResponse myGrade(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return myGradeService.get(caller, projectId);
    }

    @GetMapping("/grading")
    public GradingSheetResponse sheet(@AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return gradingService.getSheet(caller, projectId);
    }

    @PutMapping("/grading/scores")
    public GradingSheetResponse save(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody ScoresRequest request) {
        return gradingService.saveScores(caller, projectId, request.scores());
    }

    @PostMapping("/grading/submit")
    public GradingSheetResponse submit(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long projectId,
            @Valid @RequestBody ScoresRequest request) {
        return gradingService.submitScores(caller, projectId, request.scores());
    }

    @GetMapping("/grades")
    public List<FinalGradeResponse> finalGrades(
            @AuthenticationPrincipal AuthenticatedUser caller, @PathVariable Long projectId) {
        return gradingService.getFinalGrades(caller, projectId);
    }
}
