package pt.ua.juryflow.client.admin.model;

/** {@code initialPassword} is only filled once, on a committed import. */
public record ImportRowResult(
        int rowNumber, String studentNumber, String username, ImportRowStatus status, String message,
        String initialPassword) {
}
