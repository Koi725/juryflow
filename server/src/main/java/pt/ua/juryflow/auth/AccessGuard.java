package pt.ua.juryflow.auth;

import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.user.Role;

/** Server-side authorization checks. Services call these before doing any work. */
public final class AccessGuard {

    private AccessGuard() {
    }

    public static void requireRole(AuthenticatedUser caller, Role required) {
        if (!caller.hasRole(required)) {
            throw new ForbiddenException("Requires role " + required);
        }
    }

    public static void requireStudent(AuthenticatedUser caller) {
        requireRole(caller, Role.STUDENT);
    }

    public static void requireProfessor(AuthenticatedUser caller) {
        requireRole(caller, Role.PROFESSOR);
    }

    public static void requireAdmin(AuthenticatedUser caller) {
        if (!caller.admin()) {
            throw new ForbiddenException("Requires administrator privileges");
        }
    }

    /** Relationship check: the caller must stand in one of the relations that were computed by the service. */
    public static void require(boolean allowed, String message) {
        if (!allowed) {
            throw new ForbiddenException(message);
        }
    }
}
