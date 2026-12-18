package pt.ua.juryflow.client.admin.model;

public record RegisterProfessorRequest(
        String username, String password, String fullName, String email, boolean admin) {
}
