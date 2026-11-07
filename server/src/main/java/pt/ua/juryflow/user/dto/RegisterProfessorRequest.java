package pt.ua.juryflow.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterProfessorRequest(
        @NotBlank @Size(min = 3, max = 64) @Pattern(regexp = UserRules.USERNAME_REGEX, message = UserRules.USERNAME_MESSAGE)
        String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 200) String fullName,
        @NotBlank @Size(max = 255) @Email String email,
        Boolean admin) {

    public boolean isAdminRequested() {
        return Boolean.TRUE.equals(admin);
    }
}
