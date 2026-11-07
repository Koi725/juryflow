package pt.ua.juryflow.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        // 72 is the BCrypt input limit
        @NotBlank @Size(min = 8, max = 72) String newPassword) {
}
