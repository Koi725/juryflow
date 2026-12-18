package pt.ua.juryflow.client.common.session;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import pt.ua.juryflow.client.common.model.UserResponse;

/** Who is signed in. Changed on the JavaFX thread only; the token itself lives in the ApiClient. */
public class Session {

    private final ReadOnlyObjectWrapper<UserResponse> user = new ReadOnlyObjectWrapper<>();

    public void start(UserResponse signedIn) {
        user.set(signedIn);
    }

    public void end() {
        user.set(null);
    }

    public UserResponse user() {
        return user.get();
    }

    public ReadOnlyObjectProperty<UserResponse> userProperty() {
        return user.getReadOnlyProperty();
    }

    public boolean isSignedIn() {
        return user.get() != null;
    }

    public boolean isStudent() {
        return isSignedIn() && user.get().isStudent();
    }

    public boolean isProfessor() {
        return isSignedIn() && user.get().isProfessor();
    }

    public boolean isAdmin() {
        return isProfessor() && user.get().admin();
    }
}
