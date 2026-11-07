package pt.ua.juryflow.project;

/**
 * How the caller relates to one project. Authorization decisions depend on role AND relationship, so services
 * build this once and ask {@link ProjectPolicy}; the policy itself needs no database and is unit tested.
 */
public record ProjectRelations(
        boolean student, boolean professor, boolean admin, boolean member, boolean supervisor, boolean jury) {

    public static ProjectRelations none(boolean student, boolean professor, boolean admin) {
        return new ProjectRelations(student, professor, admin, false, false, false);
    }
}
