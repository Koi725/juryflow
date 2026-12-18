package pt.ua.juryflow.client.auth.model;

public record LoginRequest(
        String username, String password) {
}
