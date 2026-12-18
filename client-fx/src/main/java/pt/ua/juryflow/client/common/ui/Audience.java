package pt.ua.juryflow.client.common.ui;

import pt.ua.juryflow.client.common.session.Session;

/** Who may open a screen. The server still checks every call; this only hides what a role may not do. */
public enum Audience {
    STUDENT,
    PROFESSOR,
    ADMIN,
    EVERYONE;

    public boolean admits(Session session) {
        return switch (this) {
            case STUDENT -> session.isStudent();
            case PROFESSOR -> session.isProfessor();
            case ADMIN -> session.isAdmin();
            case EVERYONE -> session.isSignedIn();
        };
    }
}
