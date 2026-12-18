package pt.ua.juryflow.client.common.model;

public record UserResponse(
        Long id, String username, String fullName, String email, Role role, boolean admin, boolean active,
        String studentNumber, boolean mustChangePassword) {

    public boolean isStudent() {
        return role == Role.STUDENT;
    }

    public boolean isProfessor() {
        return role == Role.PROFESSOR;
    }
}
