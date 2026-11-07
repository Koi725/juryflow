package pt.ua.juryflow.edition.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CourseRequest(
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 200) String name) {
}
