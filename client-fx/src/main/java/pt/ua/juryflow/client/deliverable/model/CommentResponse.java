package pt.ua.juryflow.client.deliverable.model;

import java.time.Instant;
import pt.ua.juryflow.client.common.model.PersonRef;

public record CommentResponse(
        Long id, PersonRef author, Instant at, String text) {
}
