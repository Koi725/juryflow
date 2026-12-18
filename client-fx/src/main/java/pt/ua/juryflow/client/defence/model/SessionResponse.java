package pt.ua.juryflow.client.defence.model;

import java.util.List;
import pt.ua.juryflow.client.common.model.PersonRef;

public record SessionResponse(
        Long projectId, List<Attendance> attendance, List<Time> times, List<Behaviour> behaviour, boolean closed) {

    public record Attendance(PersonRef person, ParticipantRole role, boolean present) {
    }

    public record Time(String party, int plannedMin, int usedMin) {
    }

    public record Behaviour(PersonRef student, String note) {
    }
}
