package pt.ua.juryflow.client.deliverable.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.api.DownloadedFile;
import pt.ua.juryflow.client.support.StubServer;

class DeliverableServiceTest {

    private static final String MILESTONE = "{\"id\":2,\"editionId\":1,\"name\":\"Final\",\"description\":\"d\","
            + "\"deadline\":\"2026-06-01T10:00:00Z\",\"position\":2,\"type\":\"FINAL\"}";

    private static String submission(long id, int version, String status) {
        return "{\"id\":" + id + ",\"projectId\":4,\"milestoneId\":2,\"version\":" + version + ",\"fileName\":\"r.pdf\","
                + "\"fileSizeKb\":1,\"sizeBytes\":10,\"status\":\"" + status + "\",\"late\":false,\"comments\":[]}";
    }

    private static String error(int status, String code) {
        return "{\"status\":" + status + ",\"code\":\"" + code + "\",\"message\":\"m\"}";
    }

    @Test
    void listsOneRowPerMilestone() {
        String body = "[{\"milestone\":" + MILESTONE + ",\"submission\":null},{\"milestone\":" + MILESTONE
                + ",\"submission\":" + submission(9, 2, "SUBMITTED") + "}]";
        try (StubServer stub = new StubServer().on("GET", "/api/projects/4/deliverables", 200, body)) {
            List<DeliverableRowResponse> rows = new DeliverableService(stub.client()).list(4);
            assertThat(rows).hasSize(2);
            assertThat(rows.get(0).submission()).isNull();
            assertThat(rows.get(1).submission().version()).isEqualTo(2);
            assertThat(rows.get(1).submission().status()).isEqualTo(SubmissionStatus.SUBMITTED);
        }
    }

    @Test
    void uploadsMultipartWithFileMilestoneAndNotes(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("report.pdf"), "PDFDATA");
        try (StubServer stub = new StubServer().on("POST", "/api/projects/4/deliverables", 201, submission(9, 1, "SUBMITTED"))) {
            SubmissionResponse created = new DeliverableService(stub.client()).upload(4, 2, file, "my notes");
            assertThat(created.id()).isEqualTo(9);
            StubServer.Recorded request = stub.lastRequest();
            assertThat(request.header("Content-Type")).startsWith("multipart/form-data; boundary=");
            assertThat(request.bodyText()).contains("name=\"file\"; filename=\"report.pdf\"", "Content-Type: application/pdf",
                    "PDFDATA", "name=\"milestoneId\"", "\r\n\r\n2\r\n", "name=\"notes\"", "my notes");
        }
    }

    @Test
    void leavesOutEmptyNotes(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("code.zip"), "Z");
        try (StubServer stub = new StubServer().on("POST", "/api/projects/4/deliverables", 201, submission(9, 1, "SUBMITTED"))) {
            new DeliverableService(stub.client()).upload(4, 2, file, " ");
            assertThat(stub.lastRequest().bodyText()).doesNotContain("name=\"notes\"").contains("application/zip");
        }
    }

    @Test
    void mapsUploadErrors(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("a.pdf"), "x");
        for (String code : List.of("PROJECT_NOT_OPEN", "FINAL_DEADLINE_PASSED", "ALREADY_ACKNOWLEDGED")) {
            try (StubServer stub = new StubServer().on("POST", "/api/projects/4/deliverables", 409, error(409, code))) {
                ApiException e = catchThrowableOfType(ApiException.class,
                        () -> new DeliverableService(stub.client()).upload(4, 2, file, null));
                assertThat(e.status()).isEqualTo(409);
                assertThat(e.code()).isEqualTo(code);
            }
        }
    }

    @Test
    void downloadsWithTheServerFileName() {
        try (StubServer stub = new StubServer().on("GET", "/api/deliverables/9/download", 200, "BYTES",
                Map.of("Content-Disposition", "attachment; filename=\"report.pdf\"", "Content-Type", "application/pdf"))) {
            DownloadedFile file = new DeliverableService(stub.client()).download(9);
            assertThat(file.fileName()).isEqualTo("report.pdf");
            assertThat(new String(file.content())).isEqualTo("BYTES");
        }
    }

    @Test
    void readsAwaitingReviewAndReview() {
        String item = "{\"project\":{\"id\":4,\"editionId\":1,\"theme\":\"T\",\"state\":\"IN_PROGRESS\",\"members\":[]},\"milestone\":"
                + MILESTONE + ",\"submission\":" + submission(9, 1, "SUBMITTED") + "}";
        try (StubServer stub = new StubServer()
                .on("GET", "/api/deliverables/awaiting-review", 200, "[" + item + "]")
                .on("GET", "/api/deliverables/9/review", 200, item)) {
            DeliverableService service = new DeliverableService(stub.client());
            assertThat(service.awaitingReview()).hasSize(1);
            assertThat(service.review(9).project().theme()).isEqualTo("T");
            assertThat(service.review(9).milestone().name()).isEqualTo("Final");
        }
    }

    @Test
    void acknowledgesAndMapsConflicts() {
        try (StubServer stub = new StubServer().on("POST", "/api/deliverables/9/acknowledge", 200, submission(9, 1, "ACKNOWLEDGED"))) {
            assertThat(new DeliverableService(stub.client()).acknowledge(9).status()).isEqualTo(SubmissionStatus.ACKNOWLEDGED);
        }
        for (String code : List.of("ALREADY_ACKNOWLEDGED", "SUPERSEDED")) {
            try (StubServer stub = new StubServer().on("POST", "/api/deliverables/9/acknowledge", 409, error(409, code))) {
                ApiException e = catchThrowableOfType(ApiException.class, () -> new DeliverableService(stub.client()).acknowledge(9));
                assertThat(e.code()).isEqualTo(code);
            }
        }
    }

    @Test
    void commentsAndMapsSuperseded() {
        try (StubServer stub = new StubServer().on("POST", "/api/deliverables/9/comments", 200, submission(9, 1, "SUBMITTED"))) {
            new DeliverableService(stub.client()).comment(9, "Please fix chapter 2");
            assertThat(stub.lastRequest().bodyText()).isEqualTo("{\"text\":\"Please fix chapter 2\"}");
        }
        try (StubServer stub = new StubServer().on("POST", "/api/deliverables/9/comments", 409, error(409, "SUPERSEDED"))) {
            ApiException e = catchThrowableOfType(ApiException.class, () -> new DeliverableService(stub.client()).comment(9, "abc"));
            assertThat(e.code()).isEqualTo("SUPERSEDED");
        }
    }
}
