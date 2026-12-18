package pt.ua.juryflow.client.defence.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class DefenceValidationTest {

    private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");

    private static ScheduleDefenceRequest request(String date, String time, String room, int duration, List<Long> jury) {
        return new ScheduleDefenceRequest(date, time, room, duration, jury);
    }

    @Test
    void acceptsAValidSchedule() {
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "B101", 60, List.of(1L, 2L, 3L)), NOW)).isEmpty();
    }

    @Test
    void parsesUtcDateAndTime() {
        assertThat(DefenceValidation.toInstant("2027-02-01", "09:15")).isEqualTo(Instant.parse("2027-02-01T09:15:00Z"));
        assertThat(DefenceValidation.toInstant("2027-02-30", "09:15")).isNull();
        assertThat(DefenceValidation.toInstant("2027-02-01", "24:00")).isNull();
        assertThat(DefenceValidation.toInstant("1/2/2027", "09:15")).isNull();
    }

    @Test
    void convertsLocalTimeToUtcAcrossZones() {
        java.time.ZoneId tokyo = java.time.ZoneId.of("Asia/Tokyo");
        java.time.ZoneId newYork = java.time.ZoneId.of("America/New_York");
        java.time.ZoneId lisbon = java.time.ZoneId.of("Europe/Lisbon");
        assertThat(DefenceValidation.toUtc("2027-02-01", "09:15", tokyo)).containsExactly("2027-02-01", "00:15");
        assertThat(DefenceValidation.toUtc("2027-02-01", "02:00", tokyo)).containsExactly("2027-01-31", "17:00");
        assertThat(DefenceValidation.toUtc("2027-02-01", "22:30", newYork)).containsExactly("2027-02-02", "03:30");
        assertThat(DefenceValidation.toUtc("2027-02-01", "10:00", lisbon)).containsExactly("2027-02-01", "10:00");
        // summer time: Lisbon is UTC+1
        assertThat(DefenceValidation.toUtc("2027-07-01", "10:00", lisbon)).containsExactly("2027-07-01", "09:00");
        assertThat(DefenceValidation.toInstant("2027-07-01", "10:00", lisbon)).isEqualTo(Instant.parse("2027-07-01T09:00:00Z"));
        assertThat(DefenceValidation.toUtc("2027-02-30", "10:00", lisbon)).isNull();
        assertThat(DefenceValidation.toUtc("2027-02-01", "25:00", lisbon)).isNull();
    }

    @Test
    void rejectsBadFormatsAndThePast() {
        assertThat(DefenceValidation.validateSchedule(request("", "", "B101", 60, List.of(1L, 2L, 3L)), NOW))
                .containsKeys("date", "time");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "9:15", "B101", 60, List.of(1L, 2L, 3L)), NOW))
                .containsKeys("date", "time");
        assertThat(DefenceValidation.validateSchedule(request("2026-12-31", "09:15", "B101", 60, List.of(1L, 2L, 3L)), NOW))
                .containsEntry("date", "The defence must be in the future");
    }

    @Test
    void checksRoomAndDurationBounds() {
        List<Long> jury = List.of(1L, 2L, 3L);
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "B", 60, jury), NOW)).containsKey("room");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "x".repeat(61), 60, jury), NOW)).containsKey("room");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 60, jury), NOW)).doesNotContainKey("room");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 14, jury), NOW)).containsKey("durationMin");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 15, jury), NOW)).doesNotContainKey("durationMin");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 180, jury), NOW)).doesNotContainKey("durationMin");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 181, jury), NOW)).containsKey("durationMin");
    }

    @Test
    void requiresExactlyThreeDistinctJuryMembers() {
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 60, List.of(1L, 2L)), NOW)).containsKey("jury");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 60, List.of(1L, 2L, 3L, 4L)), NOW)).containsKey("jury");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 60, Arrays.asList(1L, 2L, null)), NOW)).containsKey("jury");
        assertThat(DefenceValidation.validateSchedule(request("2027-02-01", "09:15", "AB", 60, List.of(1L, 2L, 2L)), NOW))
                .containsEntry("jury", "A professor can sit only once on the jury");
    }

    @Test
    void closingNeedsAStudentAndAJuryMemberPresent() {
        SessionRequest none = new SessionRequest(List.of(
                new SessionRequest.Attendance(1L, ParticipantRole.STUDENT, false),
                new SessionRequest.Attendance(2L, ParticipantRole.JURY, true)), List.of(), List.of());
        assertThat(DefenceValidation.validateClosing(none)).containsEntry("attendance", "At least one student must be present");
        SessionRequest noJury = new SessionRequest(List.of(
                new SessionRequest.Attendance(1L, ParticipantRole.STUDENT, true),
                new SessionRequest.Attendance(2L, ParticipantRole.JURY, false)), List.of(), List.of());
        assertThat(DefenceValidation.validateClosing(noJury)).containsEntry("attendance", "At least one jury member must be present");
        SessionRequest fine = new SessionRequest(List.of(
                new SessionRequest.Attendance(1L, ParticipantRole.STUDENT, true),
                new SessionRequest.Attendance(2L, ParticipantRole.JURY, true)), List.of(), List.of());
        assertThat(DefenceValidation.validateClosing(fine)).isEmpty();
    }

    @Test
    void checksTimesAndNoteLength() {
        SessionRequest bad = new SessionRequest(List.of(),
                List.of(new SessionRequest.Time("Group", 30, 10), new SessionRequest.Time("Q", 30, -1), new SessionRequest.Time("R", 30, 601)),
                List.of(new SessionRequest.Behaviour(1L, "x".repeat(1001))));
        assertThat(DefenceValidation.validateSession(bad)).containsOnlyKeys("time-1", "time-2", "note-0");
    }
}
