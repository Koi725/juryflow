package pt.ua.juryflow.client.auth.model;

public record ChangePasswordRequest(
        String currentPassword, String newPassword) {
}
