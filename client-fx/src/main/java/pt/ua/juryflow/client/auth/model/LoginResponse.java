package pt.ua.juryflow.client.auth.model;

import java.time.Instant;
import pt.ua.juryflow.client.common.model.UserResponse;

public record LoginResponse(
        String token, String tokenType, Instant expiresAt, UserResponse user) {
}
