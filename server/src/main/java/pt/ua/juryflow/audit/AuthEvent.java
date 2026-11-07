package pt.ua.juryflow.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One login attempt. Rows are never updated or deleted (the database enforces it too). */
@Entity
@Immutable
@Table(name = "auth_events")
public class AuthEvent {

    static final int USERNAME_MAX = 100;
    static final int ADDRESS_MAX = 45;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", updatable = false)
    private Long userId;

    @Column(nullable = false, updatable = false, length = USERNAME_MAX)
    private String username;

    @Column(nullable = false, updatable = false)
    private boolean success;

    @Column(name = "failure_reason", updatable = false, length = 30)
    private String failureReason;

    @Column(nullable = false, updatable = false, length = ADDRESS_MAX)
    private String address;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AuthEvent() {
        // required by JPA
    }

    private AuthEvent(Long userId, String username, boolean success, String failureReason, String address, Instant at) {
        this.userId = userId;
        this.username = cut(username, USERNAME_MAX);
        this.success = success;
        this.failureReason = failureReason;
        this.address = cut(address, ADDRESS_MAX);
        this.createdAt = at;
    }

    public static AuthEvent succeeded(Long userId, String username, String address, Instant at) {
        return new AuthEvent(userId, username, true, null, address, at);
    }

    /** {@code userId} is null when the username does not exist. */
    public static AuthEvent failed(Long userId, String username, FailureReason reason, String address, Instant at) {
        return new AuthEvent(userId, username, false, reason.name(), address, at);
    }

    private static String cut(String value, int max) {
        String text = value == null ? "" : value;
        return text.length() <= max ? text : text.substring(0, max);
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public String getAddress() {
        return address;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
