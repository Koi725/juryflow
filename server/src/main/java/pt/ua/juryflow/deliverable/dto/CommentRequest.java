package pt.ua.juryflow.deliverable.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CommentRequest(@NotNull @Size(min = 3, max = 1000) String text) {
}
