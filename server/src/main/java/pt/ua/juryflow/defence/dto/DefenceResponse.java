package pt.ua.juryflow.defence.dto;

import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.defence.Defence;
import pt.ua.juryflow.user.dto.PersonRef;

public record DefenceResponse(Long projectId, Instant startsAt, String room, int durationMin, List<PersonRef> jury) {

    public static DefenceResponse from(Defence defence) {
        return new DefenceResponse(
                defence.getProject().getId(),
                defence.getStartsAt(),
                defence.getRoom(),
                defence.getDurationMin(),
                defence.getJury().stream().map(PersonRef::from).toList());
    }
}
