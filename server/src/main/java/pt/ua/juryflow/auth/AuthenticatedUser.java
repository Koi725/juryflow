package pt.ua.juryflow.auth;

import pt.ua.juryflow.user.Role;

/** The caller resolved from a bearer token. Placed in the security context by the token filter. */
public record AuthenticatedUser(
        Long userId, String username, Role role, boolean admin, Long tokenId, boolean mustChangePassword) {

    public AuthenticatedUser(Long userId, String username, Role role, boolean admin, Long tokenId) {
        this(userId, username, role, admin, tokenId, false);
    }

    public boolean hasRole(Role expected) {
        return role == expected;
    }

    public boolean isStudent() {
        return role == Role.STUDENT;
    }

    public boolean isProfessor() {
        return role == Role.PROFESSOR;
    }
}
