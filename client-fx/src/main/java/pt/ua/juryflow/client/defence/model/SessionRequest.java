package pt.ua.juryflow.client.defence.model;

import java.util.List;

public record SessionRequest(
        List<Attendance> attendance, List<Time> times, List<Behaviour> behaviour) {

    public record Attendance(Long personId, ParticipantRole role, boolean present) {
    }

    public record Time(String party, int plannedMin, int usedMin) {
    }

    public record Behaviour(Long studentId, String note) {
    }
}
