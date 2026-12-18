package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.StubServer;

class ImportServiceTest {

    private static final String REPORT = "{\"dryRun\":true,\"committed\":false,\"totalRows\":2,\"created\":1,\"skippedExisting\":0,\"errors\":1,"
            + "\"rows\":[{\"rowNumber\":2,\"studentNumber\":\"1\",\"username\":\"a\",\"status\":\"CREATED\",\"message\":\"ok\",\"initialPassword\":null},"
            + "{\"rowNumber\":3,\"studentNumber\":\"2\",\"username\":\"b\",\"status\":\"ERROR\",\"message\":\"bad email\",\"initialPassword\":null}]}";

    @Test
    void uploadsTheFileAsMultipartWithDryRunQuery(@TempDir Path dir) throws IOException {
        Path file = Files.write(dir.resolve("students.xlsx"), new byte[] {1, 2, 3});
        try (StubServer stub = new StubServer().on("POST", "/api/editions/7/students/import", 200, REPORT)) {
            ImportReport report = new ImportService(stub.client()).importStudents(7, file, true);
            assertThat(report.dryRun()).isTrue();
            assertThat(report.rows()).hasSize(2);
            assertThat(report.rows().get(1).status()).isEqualTo(ImportRowStatus.ERROR);
            StubServer.Recorded request = stub.lastRequest();
            assertThat(request.query()).isEqualTo("dryRun=true");
            assertThat(request.header("Content-Type")).startsWith("multipart/form-data; boundary=");
            assertThat(request.bodyText()).contains("name=\"file\"; filename=\"students.xlsx\"",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        }
    }

    @Test
    void commitSendsDryRunFalseAndReadsOneTimePasswords(@TempDir Path dir) throws IOException {
        Path file = Files.write(dir.resolve("s.xlsx"), new byte[] {9});
        String committed = "{\"dryRun\":false,\"committed\":true,\"totalRows\":1,\"created\":1,\"skippedExisting\":0,\"errors\":0,"
                + "\"rows\":[{\"rowNumber\":2,\"studentNumber\":\"1\",\"username\":\"a\",\"status\":\"CREATED\",\"message\":\"ok\",\"initialPassword\":\"Xk29-pass\"}]}";
        try (StubServer stub = new StubServer().on("POST", "/api/editions/7/students/import", 200, committed)) {
            ImportReport report = new ImportService(stub.client()).importStudents(7, file, false);
            assertThat(stub.lastRequest().query()).isEqualTo("dryRun=false");
            assertThat(report.committed()).isTrue();
            assertThat(report.rows().get(0).initialPassword()).isEqualTo("Xk29-pass");
        }
    }

    @Test
    void unusableFileIsABadRequest(@TempDir Path dir) throws IOException {
        Path file = Files.write(dir.resolve("s.xlsx"), new byte[] {0});
        try (StubServer stub = new StubServer().on("POST", "/api/editions/7/students/import", 400, "{\"code\":\"VALIDATION_FAILED\",\"message\":\"missing columns\"}")) {
            ApiException error = catchThrowableOfType(ApiException.class, () -> new ImportService(stub.client()).importStudents(7, file, true));
            assertThat(error.status()).isEqualTo(400);
            assertThat(error.getMessage()).contains("missing columns");
        }
    }
}
