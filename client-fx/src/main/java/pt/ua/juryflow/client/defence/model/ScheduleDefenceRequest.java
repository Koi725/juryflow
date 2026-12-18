package pt.ua.juryflow.client.defence.model;

import java.util.List;

/** Date (yyyy-mm-dd) and time (hh:mm) are UTC; exactly 3 jury members. */
public record ScheduleDefenceRequest(
        String date, String time, String room, int durationMin, List<Long> juryIds) {
}
