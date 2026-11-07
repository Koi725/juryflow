package pt.ua.juryflow.grading.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.dto.PersonRef;

/**
 * Same shape as the client's GradingSheet. Scores are {@code studentId -> criterionId -> score};
 * {@code scale} is the scale of the computed grades.
 */
public record GradingSheetResponse(
        Long projectId,
        String projectTitle,
        WorkflowState projectState,
        List<GradingCriterionResponse> criteria,
        Scale scale,
        List<PersonRef> students,
        List<MemberScores> members,
        Long callerId,
        boolean complete) {

    public record Scale(BigDecimal min, BigDecimal max) {
    }

    /** {@code scores} is null when the caller may not see this member's sheet (not submitted, not the caller's own). */
    public record MemberScores(PersonRef member, boolean submitted, Map<Long, Map<Long, BigDecimal>> scores) {
    }
}
