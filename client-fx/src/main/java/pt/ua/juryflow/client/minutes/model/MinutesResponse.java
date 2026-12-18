package pt.ua.juryflow.client.minutes.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.defence.model.SessionResponse;
import pt.ua.juryflow.client.grading.model.FinalGradeResponse;

/** {@code official} is true once the project is GRADED. */
public record MinutesResponse(
        Long projectId, WorkflowState projectState, String projectTitle, String course, String academicYear,
        Instant startsAt, String room, int durationMin, PersonRef supervisor, List<PersonRef> jury, List<StudentLine> students,
        List<SessionResponse.Attendance> attendance, List<SessionResponse.Time> times,
        List<SessionResponse.Behaviour> behaviour, List<CriterionSummaryResponse> criteria, List<FinalGradeResponse> finals,
        BigDecimal scaleMax, boolean official) {

    public record StudentLine(Long id, String fullName, String studentNumber) {
    }
}
