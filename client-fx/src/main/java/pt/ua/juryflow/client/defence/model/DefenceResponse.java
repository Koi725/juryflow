package pt.ua.juryflow.client.defence.model;

import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.client.common.model.PersonRef;

public record DefenceResponse(
        Long projectId, Instant startsAt, String room, int durationMin, List<PersonRef> jury) {
}
