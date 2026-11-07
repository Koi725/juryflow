package pt.ua.juryflow.minutes.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.defence.dto.SessionResponse;
import pt.ua.juryflow.grading.dto.CriterionSummaryResponse;
import pt.ua.juryflow.grading.dto.FinalGradeResponse;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.dto.PersonRef;

/** The client's MinutesDocument, plus the students with their numbers and the per-criterion summary. */
public record MinutesResponse(
        Long projectId,
        WorkflowState projectState,
        String projectTitle,
        String course,
        String academicYear,
        Instant startsAt,
        String room,
        int durationMin,
        PersonRef supervisor,
        List<PersonRef> jury,
        List<StudentLine> students,
        List<SessionResponse.Attendance> attendance,
        List<SessionResponse.Time> times,
        List<SessionResponse.Behaviour> behaviour,
        List<CriterionSummaryResponse> criteria,
        List<FinalGradeResponse> finals,
        BigDecimal scaleMax,
        boolean official) {

    public record StudentLine(Long id, String fullName, String studentNumber) {
    }
}
