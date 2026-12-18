package pt.ua.juryflow.client.defence.model;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** Client-side checks of the defence forms. They return field name to message; empty means valid. */
public final class DefenceValidation {

    public static final int JURY_SIZE = 3;
    public static final int DURATION_MIN = 15;
    public static final int DURATION_MAX = 180;
    public static final int MAX_MINUTES_PER_PARTY = 600;
    public static final int NOTE_MAX = 1000;

    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    private DefenceValidation() {
    }

    /** The UTC instant of a date (yyyy-mm-dd) and a time (hh:mm); null when either is malformed. */
    public static Instant toInstant(String date, String time) {
        if (date == null || time == null || !DATE.matcher(date).matches() || !TIME.matcher(time).matches()) {
            return null;
        }
        try {
            return LocalDate.parse(date).atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC);
        } catch (DateTimeException e) {
            return null;
        }
    }

    /** The instant of a local date and time in {@code zone}; null when either is malformed. */
    public static Instant toInstant(String date, String time, java.time.ZoneId zone) {
        if (date == null || time == null || !DATE.matcher(date).matches() || !TIME.matcher(time).matches()) {
            return null;
        }
        try {
            return LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(zone).toInstant();
        } catch (DateTimeException e) {
            return null;
        }
    }

    /** A local date and time as the API's UTC {@code [date, time]}; null when malformed. */
    public static String[] toUtc(String date, String time, java.time.ZoneId zone) {
        Instant instant = toInstant(date, time, zone);
        if (instant == null) {
            return null;
        }
        java.time.ZonedDateTime utc = instant.atZone(ZoneOffset.UTC);
        return new String[] {utc.toLocalDate().toString(), String.format("%02d:%02d", utc.getHour(), utc.getMinute())};
    }

    public static Map<String, String> validateSchedule(ScheduleDefenceRequest input, Instant now) {
        Map<String, String> errors = new LinkedHashMap<>();
        String date = input.date() == null ? "" : input.date().trim();
        String time = input.time() == null ? "" : input.time().trim();
        Instant instant = toInstant(date, time);
        if (date.isEmpty()) {
            errors.put("date", "Choose the date");
        } else if (instant == null) {
            errors.put("date", "Enter a valid date and time");
        } else if (instant.isBefore(now)) {
            errors.put("date", "The defence must be in the future");
        }
        if (time.isEmpty()) {
            errors.put("time", "Choose the start time");
        } else if (!TIME.matcher(time).matches()) {
            errors.put("time", "Enter a valid time");
        }
        String room = input.room() == null ? "" : input.room().trim();
        if (room.length() < 2 || room.length() > 60) {
            errors.put("room", "Room must have 2 to 60 characters");
        }
        if (input.durationMin() < DURATION_MIN || input.durationMin() > DURATION_MAX) {
            errors.put("durationMin", "Duration must be " + DURATION_MIN + " to " + DURATION_MAX + " minutes");
        }
        List<Long> jury = input.juryIds() == null ? List.of() : input.juryIds();
        if (jury.size() != JURY_SIZE || jury.stream().anyMatch(Objects::isNull)) {
            errors.put("jury", "Choose " + JURY_SIZE + " jury members");
        } else if (new HashSet<>(jury).size() != JURY_SIZE) {
            errors.put("jury", "A professor can sit only once on the jury");
        }
        return errors;
    }

    public static Map<String, String> validateSession(SessionRequest record) {
        Map<String, String> errors = new LinkedHashMap<>();
        List<SessionRequest.Time> times = record.times() == null ? List.of() : record.times();
        for (int i = 0; i < times.size(); i++) {
            int used = times.get(i).usedMin();
            if (used < 0 || used > MAX_MINUTES_PER_PARTY) {
                errors.put("time-" + i, "Whole minutes, 0 or more");
            }
        }
        List<SessionRequest.Behaviour> notes = record.behaviour() == null ? List.of() : record.behaviour();
        for (int i = 0; i < notes.size(); i++) {
            String note = notes.get(i).note();
            if (note != null && note.length() > NOTE_MAX) {
                errors.put("note-" + i, "At most " + NOTE_MAX + " characters");
            }
        }
        return errors;
    }

    /** The session rules plus what closing needs: a student and a jury member present. */
    public static Map<String, String> validateClosing(SessionRequest record) {
        Map<String, String> errors = validateSession(record);
        List<SessionRequest.Attendance> attendance = record.attendance() == null ? List.of() : record.attendance();
        if (attendance.stream().noneMatch(a -> a.role() == ParticipantRole.STUDENT && a.present())) {
            errors.put("attendance", "At least one student must be present");
        } else if (attendance.stream().noneMatch(a -> a.role() == ParticipantRole.JURY && a.present())) {
            errors.put("attendance", "At least one jury member must be present");
        }
        return errors;
    }
}
