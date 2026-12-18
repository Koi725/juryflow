package pt.ua.juryflow.client.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.support.StubServer;

class ApiClientTest {

    @Test
    void sendsTheTokenAndReadsJson() {
        try (StubServer stub = new StubServer().on("GET", "/api/x", 200, "{\"id\":3,\"fullName\":\"Ana\",\"extra\":1}")) {
            ApiClient client = stub.client();
            client.setToken("abc");
            assertThat(client.get("/api/x", PersonRef.class)).isEqualTo(new PersonRef(3L, "Ana"));
            assertThat(stub.lastRequest().header("Authorization")).isEqualTo("Bearer abc");
        }
    }

    @Test
    void readsListsAndNoContent() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/list", 200, "[{\"id\":1,\"fullName\":\"A\"}]")
                .on("GET", "/api/none", 204, null)) {
            ApiClient client = stub.client();
            assertThat(client.getList("/api/list", PersonRef.class)).containsExactly(new PersonRef(1L, "A"));
            assertThat(client.get("/api/none", PersonRef.class)).isNull();
        }
    }

    @Test
    void mapsCodeAndFieldErrors() {
        String body = "{\"status\":400,\"code\":\"VALIDATION_FAILED\",\"message\":\"Validation failed\","
                + "\"fieldErrors\":[{\"field\":\"theme\",\"message\":\"too short\"}]}";
        try (StubServer stub = new StubServer().on("POST", "/api/p", 400, body)) {
            ApiException error = catchThrowableOfType(ApiException.class,
                    () -> stub.client().post("/api/p", Map.of("a", 1), PersonRef.class));
            assertThat(error.status()).isEqualTo(400);
            assertThat(error.code()).isEqualTo("VALIDATION_FAILED");
            assertThat(error.fieldErrors()).containsEntry("theme", "too short");
        }
    }

    @Test
    void readsRetryAfterOn429() {
        try (StubServer stub = new StubServer().on("POST", "/api/auth/login", 429,
                "{\"code\":\"TOO_MANY_ATTEMPTS\",\"message\":\"wait\"}", Map.of("Retry-After", "42"))) {
            ApiException error = catchThrowableOfType(ApiException.class,
                    () -> stub.client().postAnonymous("/api/auth/login", Map.of(), PersonRef.class));
            assertThat(error.isTooManyAttempts()).isTrue();
            assertThat(error.retryAfterSeconds()).isEqualTo(42);
        }
    }

    @Test
    void clears401SessionAndNotifies() {
        try (StubServer stub = new StubServer().on("GET", "/api/me", 401, "{\"code\":\"UNAUTHORIZED\",\"message\":\"no\"}")) {
            ApiClient client = stub.client();
            client.setToken("t");
            AtomicBoolean notified = new AtomicBoolean();
            client.onUnauthorized(() -> notified.set(true));
            assertThatThrownBy(() -> client.get("/api/me", PersonRef.class)).isInstanceOf(ApiException.class);
            assertThat(client.hasToken()).isFalse();
            assertThat(notified).isTrue();
        }
    }

    @Test
    void notifiesForcedPasswordChange() {
        try (StubServer stub = new StubServer().on("GET", "/api/x", 403,
                "{\"code\":\"PASSWORD_CHANGE_REQUIRED\",\"message\":\"change\"}")) {
            ApiClient client = stub.client();
            AtomicBoolean notified = new AtomicBoolean();
            client.onPasswordChangeRequired(() -> notified.set(true));
            ApiException error = catchThrowableOfType(ApiException.class, () -> client.get("/api/x", PersonRef.class));
            assertThat(error.isPasswordChangeRequired()).isTrue();
            assertThat(notified).isTrue();
        }
    }

    @Test
    void unreachableServerIsANetworkError() {
        ApiClient client = new ApiClient("http://127.0.0.1:1", java.time.Duration.ofSeconds(2));
        ApiException error = catchThrowableOfType(ApiException.class, () -> client.get("/api/health", PersonRef.class));
        assertThat(error.isNetwork()).isTrue();
    }

    @Test
    void downloadsWithTheServerFileName() {
        try (StubServer stub = new StubServer().on("GET", "/api/f", 200, "%PDF-1",
                Map.of("Content-Disposition", "attachment; filename=\"minutes.pdf\"", "Content-Type", "application/pdf"))) {
            DownloadedFile file = stub.client().download("/api/f", "fallback.pdf");
            assertThat(file.fileName()).isEqualTo("minutes.pdf");
            assertThat(new String(file.content())).isEqualTo("%PDF-1");
        }
    }

    @Test
    void buildsMultipartAndQuery() {
        try (StubServer stub = new StubServer().on("POST", "/api/up", 201, "{\"id\":1,\"fullName\":\"x\"}")) {
            stub.client().postMultipart(Query.path("/api/up").param("dryRun", true).param("empty", "").build(),
                    new Multipart().text("milestoneId", "4").file("file", "a.pdf", "application/pdf", new byte[] {1, 2}),
                    PersonRef.class);
            StubServer.Recorded request = stub.lastRequest();
            assertThat(request.query()).isEqualTo("dryRun=true");
            assertThat(request.header("Content-Type")).startsWith("multipart/form-data; boundary=");
            assertThat(request.bodyText()).contains("name=\"milestoneId\"", "filename=\"a.pdf\"");
        }
    }

    @Test
    void parsesContentDisposition() {
        assertThat(ApiClient.fileNameFrom("attachment; filename*=UTF-8''r%C3%A9sum%C3%A9.pdf")).isEqualTo("résumé.pdf");
        assertThat(ApiClient.fileNameFrom(null)).isNull();
        assertThat(List.of()).isEmpty();
    }
}
