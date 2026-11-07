package pt.ua.juryflow.edition.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record EditionRequest(
        @NotBlank @Pattern(regexp = "\\d{4}/\\d{4}", message = "must look like 2025/2026") String academicYear) {
}
