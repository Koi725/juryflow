package pt.ua.juryflow.defence.dto;

import java.util.List;
import pt.ua.juryflow.defence.ParticipantRole;
import pt.ua.juryflow.user.dto.PersonRef;

/** Same shape as the client's SessionRecord. */
public record SessionResponse(
        Long projectId,
        List<Attendance> attendance,
        List<Time> times,
        List<Behaviour> behaviour,
        boolean closed) {

    public record Attendance(PersonRef person, ParticipantRole role, boolean present) {
    }

    public record Time(String party, int plannedMin, int usedMin) {
    }

    public record Behaviour(PersonRef student, String note) {
    }
}
