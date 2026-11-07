package pt.ua.juryflow.user;

import org.springframework.data.jpa.domain.Specification;

/** Optional filters for the admin user list. A null or blank value means "do not filter". */
final class UserSpecifications {

    private UserSpecifications() {
    }

    static Specification<User> matching(Role role, Boolean active, String text) {
        return Specification.allOf(hasRole(role), isActive(active), containsText(text));
    }

    private static Specification<User> hasRole(Role role) {
        return (root, query, builder) -> role == null ? null : builder.equal(root.get("role"), role);
    }

    private static Specification<User> isActive(Boolean active) {
        return (root, query, builder) -> active == null ? null : builder.equal(root.get("active"), active);
    }

    private static Specification<User> containsText(String text) {
        return (root, query, builder) -> {
            if (text == null || text.isBlank()) {
                return null;
            }
            String pattern = "%" + escapeLike(text.trim().toLowerCase()) + "%";
            return builder.or(
                    builder.like(builder.lower(root.get("username")), pattern, '\\'),
                    builder.like(builder.lower(root.get("fullName")), pattern, '\\'),
                    builder.like(builder.lower(root.get("email")), pattern, '\\'),
                    builder.like(builder.lower(root.get("studentNumber")), pattern, '\\'));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
