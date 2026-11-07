package pt.ua.juryflow.user.dto;

import pt.ua.juryflow.user.User;

/** A person shown by name in lists and headers. */
public record PersonRef(Long id, String fullName) {

    public static PersonRef from(User user) {
        return new PersonRef(user.getId(), user.getFullName());
    }
}
