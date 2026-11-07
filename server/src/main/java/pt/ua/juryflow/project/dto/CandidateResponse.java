package pt.ua.juryflow.project.dto;

import pt.ua.juryflow.user.User;

/** Same shape as the client's Student. */
public record CandidateResponse(
        Long id, String studentNumber, String username, String fullName, String email, boolean active) {

    public static CandidateResponse from(User user) {
        return new CandidateResponse(
                user.getId(), user.getStudentNumber(), user.getUsername(), user.getFullName(), user.getEmail(),
                user.isActive());
    }
}
