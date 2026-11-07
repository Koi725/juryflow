package pt.ua.juryflow.user.dto;

import jakarta.validation.constraints.NotNull;

public record SetAdminRequest(@NotNull Boolean admin) {
}
