package pt.ua.juryflow.client.project.model;

public record CandidateResponse(
        Long id, String studentNumber, String username, String fullName, String email, boolean active) {
}
