package pt.ua.juryflow.client.admin.model;

public record RegisterStudentRequest(
        String username, String password, String fullName, String email, String studentNumber) {
}
