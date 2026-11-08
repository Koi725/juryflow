package pt.ua.juryflow.minutes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.defence.ParticipantRole;
import pt.ua.juryflow.defence.dto.SessionResponse;
import pt.ua.juryflow.grading.dto.CriterionSummaryResponse;
import pt.ua.juryflow.grading.dto.FinalGradeResponse;
import pt.ua.juryflow.minutes.dto.MinutesResponse;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.dto.PersonRef;

/** Layout of the rendered PDF (no Spring): page size, page count, and where the sections and signature lines sit. */
class PdfMinutesRendererLayoutTest {

    private final PdfMinutesRenderer renderer = new PdfMinutesRenderer();

    private static MinutesResponse minutes(int students, int noteLines) {
        List<PersonRef> jury = List.of(new PersonRef(101L, "Rui Jury"), new PersonRef(102L, "Sofia Jury"),
                new PersonRef(103L, "Marta Jury"));
        PersonRef supervisor = new PersonRef(100L, "Carlos Supervisor");
        List<MinutesResponse.StudentLine> lines = new ArrayList<>();
        List<SessionResponse.Attendance> attendance = new ArrayList<>();
        List<SessionResponse.Behaviour> behaviour = new ArrayList<>();
        List<CriterionSummaryResponse.StudentAverage> averages = new ArrayList<>();
        List<FinalGradeResponse> finals = new ArrayList<>();
        for (int i = 1; i <= students; i++) {
            PersonRef student = new PersonRef((long) i, "Student Number" + i);
            lines.add(new MinutesResponse.StudentLine((long) i, student.fullName(), "10" + (1000 + i)));
            attendance.add(new SessionResponse.Attendance(student, ParticipantRole.STUDENT, true));
            behaviour.add(new SessionResponse.Behaviour(student, ("Clear and well prepared. ").repeat(noteLines)));
            averages.add(new CriterionSummaryResponse.StudentAverage(student, new BigDecimal("14.50")));
            finals.add(new FinalGradeResponse(student, List.of(new BigDecimal("14"), new BigDecimal("15"),
                    new BigDecimal("14")), new BigDecimal("14.33")));
        }
        jury.forEach(j -> attendance.add(new SessionResponse.Attendance(j, ParticipantRole.JURY, true)));
        List<SessionResponse.Time> times = List.of(new SessionResponse.Time("Group", 30, 28),
                new SessionResponse.Time("Questions", 15, 17));
        List<CriterionSummaryResponse> criteria = List.of(
                new CriterionSummaryResponse(1L, "Report quality", new BigDecimal("50"), BigDecimal.ZERO,
                        new BigDecimal("20"), averages),
                new CriterionSummaryResponse(2L, "Technical solution", new BigDecimal("50"), BigDecimal.ZERO,
                        new BigDecimal("20"), averages));
        return new MinutesResponse(7L, WorkflowState.GRADED, "Layout test project", "PRJ", "2025/2026",
                Instant.parse("2099-06-18T10:00:00Z"), "Room B2.04", 45, supervisor, jury, lines, attendance, times,
                behaviour, criteria, finals, new BigDecimal("20"), true);
    }

    @Test
    void aMinimalDocumentIsOneA4PageWithTheSignaturesAtTheBottomOfThatPage() throws Exception {
        MinutesResponse m = minutes(1, 1);
        MinutesResponse minimal = new MinutesResponse(m.projectId(), m.projectState(), m.projectTitle(), m.course(),
                m.academicYear(), m.startsAt(), m.room(), m.durationMin(), m.supervisor(), m.jury().subList(0, 1),
                m.students(), List.of(), List.of(), List.of(), List.of(), m.finals(), m.scaleMax(), true);

        PdfLayout pdf = PdfLayout.read(renderer.render(minimal));

        org.assertj.core.api.Assertions.assertThat(pdf.pages).isEqualTo(1);
        MinutesLayoutAssertions.assertLayout(pdf, 1);
    }

    @Test
    void aTypicalDocumentPutsTheSignaturesOnAPageOfTheirOwnWhenTheyDoNotFit() throws Exception {
        PdfLayout pdf = PdfLayout.read(renderer.render(minutes(2, 1)));

        org.assertj.core.api.Assertions.assertThat(pdf.pages).isEqualTo(2);
        MinutesLayoutAssertions.assertLayout(pdf, 2);
        org.assertj.core.api.Assertions.assertThat(pdf.first("Final grades").page()).isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(pdf.first("Signatures").page()).isEqualTo(2);
    }

    @Test
    void aLongDocumentKeepsTheSignaturesOnTheLastPage() throws Exception {
        PdfLayout pdf = PdfLayout.read(renderer.render(minutes(5, 25)));

        org.assertj.core.api.Assertions.assertThat(pdf.pages).isGreaterThanOrEqualTo(2);
        MinutesLayoutAssertions.assertLayout(pdf, 4);
    }

    @Test
    void aDraftDocumentHasTheSameLayoutWithTheDraftNoteUnderTheTitle() throws Exception {
        MinutesResponse m = minutes(3, 2);
        MinutesResponse draft = new MinutesResponse(m.projectId(), WorkflowState.DEFENDED, m.projectTitle(), m.course(),
                m.academicYear(), m.startsAt(), m.room(), m.durationMin(), m.supervisor(), m.jury(), m.students(),
                m.attendance(), m.times(), m.behaviour(), m.criteria(), m.finals(), m.scaleMax(), false);

        PdfLayout pdf = PdfLayout.read(renderer.render(draft));

        MinutesLayoutAssertions.assertLayout(pdf, 2);
        org.assertj.core.api.Assertions.assertThat(pdf.first("DRAFT").top()).isGreaterThan(pdf.first("Defence minutes").top());
    }
}
