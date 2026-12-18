package pt.ua.juryflow.client.common.model;

public record HealthResponse(
        String status, String database, String version) {

    public boolean isUp() {
        return "UP".equals(status);
    }
}
