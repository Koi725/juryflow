package pt.ua.juryflow.client.grading.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.WorkflowState;

public record GradingSheetResponse(
        Long projectId, String projectTitle, WorkflowState projectState, List<GradingCriterionResponse> criteria,
        Scale scale, List<PersonRef> students, List<MemberScores> members, Long callerId, boolean complete) {

    public record Scale(BigDecimal min, BigDecimal max) {
    }

    /** {@code scores} is studentId to criterionId to score; null when not visible to the caller. */
    public record MemberScores(PersonRef member, boolean submitted, Map<Long, Map<Long, BigDecimal>> scores) {
    }
}
