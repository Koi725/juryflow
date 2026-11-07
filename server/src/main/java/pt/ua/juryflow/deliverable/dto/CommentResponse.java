package pt.ua.juryflow.deliverable.dto;

import java.time.Instant;
import pt.ua.juryflow.user.dto.PersonRef;

public record CommentResponse(Long id, PersonRef author, Instant at, String text) {
}
