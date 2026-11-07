package pt.ua.juryflow.project.dto;

import jakarta.validation.constraints.NotNull;

public record SupervisorRequest(@NotNull Long supervisorId) {
}
