package pt.ua.juryflow.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import pt.ua.juryflow.ApiIntegrationTest;

class StudentImportIT extends ApiIntegrationTest {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static MockMultipartHttpServletRequestBuilder upload(long edition, byte[] bytes, String filename) {
        return multipart("/api/editions/" + edition + "/students/import")
                .file(new MockMultipartFile("file", filename, XLSX, bytes));
    }

    private static MockMultipartHttpServletRequestBuilder upload(long edition, byte[] bytes) {
        return upload(edition, bytes, "students.xlsx");
    }

    @Test
    void dryRunValidatesAndReportsButWritesNothing() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        String id = unique();
        byte[] file = XlsxFixture.students(List.of(
                XlsxFixture.row("DR1" + id, "Ana Silva", "ana@example.com", "dr-ana-" + id),
                XlsxFixture.row("DR2" + id, "Rui Costa", "rui@example.com", "dr-rui-" + id)));

        mvc.perform(upload(edition, file).param("dryRun", "true").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.committed").value(false))
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.created").value(2))
                .andExpect(jsonPath("$.rows[0].status").value("CREATED"))
                .andExpect(jsonPath("$.rows[0].rowNumber").value(2))
                .andExpect(jsonPath("$.rows[0].initialPassword").doesNotExist());

        assertThat(userRepository.existsByUsername("dr-ana-" + id)).isFalse();
        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void importCreatesStudentsEnrolsThemAndReturnsInitialPasswords() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        String id = unique();
        byte[] file = XlsxFixture.students(List.of(
                XlsxFixture.row("IM1" + id, "Ana Silva", "ana@example.com", "im-ana-" + id),
                XlsxFixture.row("IM2" + id, "Rui Costa", "rui@example.com", "im-rui-" + id)));

        String body = mvc.perform(upload(edition, file).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(false))
                .andExpect(jsonPath("$.committed").value(true))
                .andExpect(jsonPath("$.created").value(2))
                .andExpect(jsonPath("$.errors").value(0))
                .andExpect(jsonPath("$.rows[0].status").value("CREATED"))
                .andReturn().getResponse().getContentAsString();

        String password = JsonPath.read(body, "$.rows[0].initialPassword");
        assertThat(password).hasSize(PasswordGenerator.LENGTH);
        assertThat(login("im-ana-" + id, password)).isNotBlank();

        var ana = userRepository.findByUsername("im-ana-" + id).orElseThrow();
        assertThat(ana.getStudentNumber()).isEqualTo("IM1" + id);
        assertThat(ana.getFullName()).isEqualTo("Ana Silva");
        assertThat(ana.getPasswordHash()).startsWith("$2");
        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void reimportingSkipsExistingStudentsAndEnrolsThemInTheNewEdition() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        long first = createEdition(admin, course, "2024/2025");
        long second = createEdition(admin, course, "2025/2026");
        String id = unique();
        byte[] file = XlsxFixture.students(List.of(
                XlsxFixture.row("RE1" + id, "Ana Silva", "ana@example.com", "re-ana-" + id)));

        mvc.perform(upload(first, file).with(as(admin))).andExpect(status().isOk());

        mvc.perform(upload(first, file).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.committed").value(true))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.skippedExisting").value(1))
                .andExpect(jsonPath("$.rows[0].status").value("SKIPPED_EXISTING"))
                .andExpect(jsonPath("$.rows[0].message").value(org.hamcrest.Matchers.containsString("already in this edition")))
                .andExpect(jsonPath("$.rows[0].initialPassword").doesNotExist());

        mvc.perform(upload(second, file).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skippedExisting").value(1))
                .andExpect(jsonPath("$.rows[0].message").value(org.hamcrest.Matchers.containsString("added to this edition")));
        mvc.perform(get("/api/editions/" + second + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(1));
        assertThat(userRepository.findByStudentNumberIn(List.of("RE1" + id))).hasSize(1);
    }

    @Test
    void anyRowErrorMeansNothingIsWritten() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        String id = unique();
        String taken = newStudent().getUsername();
        byte[] file = XlsxFixture.students(List.of(
                XlsxFixture.row("OK1" + id, "Good Student", "good@example.com", "ok-good-" + id),
                XlsxFixture.row("BAD" + id, "", "not-an-email", "x"),
                XlsxFixture.row("DUP" + id, "Taken Username", "t@example.com", taken),
                XlsxFixture.row("OK1" + id, "Same Number", "s@example.com", "ok-same-" + id),
                XlsxFixture.row("OK2" + id, "Same Username", "u@example.com", "ok-good-" + id)));

        mvc.perform(upload(edition, file).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(false))
                .andExpect(jsonPath("$.committed").value(false))
                .andExpect(jsonPath("$.totalRows").value(5))
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.errors").value(4))
                .andExpect(jsonPath("$.rows[0].status").value("CREATED"))
                .andExpect(jsonPath("$.rows[0].initialPassword").doesNotExist())
                .andExpect(jsonPath("$.rows[1].status").value("ERROR"))
                .andExpect(jsonPath("$.rows[1].message").value(org.hamcrest.Matchers.containsString("full_name is required")))
                .andExpect(jsonPath("$.rows[1].message").value(org.hamcrest.Matchers.containsString("email")))
                .andExpect(jsonPath("$.rows[1].message").value(org.hamcrest.Matchers.containsString("username")))
                .andExpect(jsonPath("$.rows[2].message").value(org.hamcrest.Matchers.containsString("already used by another account")))
                .andExpect(jsonPath("$.rows[3].message").value(org.hamcrest.Matchers.containsString("Duplicate student_number")))
                .andExpect(jsonPath("$.rows[4].message").value(org.hamcrest.Matchers.containsString("Duplicate username")));

        assertThat(userRepository.existsByUsername("ok-good-" + id)).isFalse();
        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void numericCellsAndBlankRowsAreHandled() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        String id = unique();
        long number = 90000000L + Math.abs(id.hashCode() % 1_000_000);
        byte[] file = XlsxFixture.students(
                List.of("Student Number", "FULL_NAME", " Email ", "username", "ignored column"),
                List.of(
                        List.of(number, "Numeric Student", "num@example.com", "num-" + id, "x"),
                        List.of("", "", "", ""),
                        List.of(number + 1, "Another", "another@example.com", "num2-" + id)));

        mvc.perform(upload(edition, file).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.committed").value(true))
                .andExpect(jsonPath("$.rows[0].studentNumber").value(String.valueOf(number)))
                .andExpect(jsonPath("$.rows[1].rowNumber").value(4));
    }

    @Test
    void unusableFilesAreRejectedWithJsonErrors() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        mvc.perform(upload(edition, "student_number,full_name\n1,Ana".getBytes(), "students.csv").with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only .xlsx files are supported"));
        mvc.perform(upload(edition, "this is not a workbook".getBytes()).with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The file is not a valid .xlsx workbook"));
        mvc.perform(upload(edition, new byte[0]).with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No file uploaded"));
        mvc.perform(upload(edition, XlsxFixture.students(List.of("student_number", "full_name"), List.of()))
                        .with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing required column(s): email, username"));
        mvc.perform(upload(edition, XlsxFixture.students(List.of())).with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The file contains no student rows"));
        mvc.perform(multipart("/api/editions/" + edition + "/students/import").with(as(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theImportStaysLimitedTo2MbEvenThoughDeliverablesMayBeLarger() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        byte[] threeMegabytes = new byte[3 * 1024 * 1024];

        mvc.perform(upload(edition, threeMegabytes).with(as(admin)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
    }

    @Test
    void unknownEditionIsNotFound() throws Exception {
        mvc.perform(upload(999999L, XlsxFixture.students(List.of(XlsxFixture.row("1", "A", "a@b.pt", "abc"))))
                        .with(as(adminToken())))
                .andExpect(status().isNotFound());
    }

    @Test
    void importIsAdminOnly() throws Exception {
        byte[] file = XlsxFixture.students(List.of(XlsxFixture.row("AUTHZ", "A", "a@b.pt", "authz-user")));
        assertAdminOnly(token -> upload(1L, file).with(as(token)));
        assertAdminOnly(token -> upload(1L, file).param("dryRun", "true").with(as(token)));
    }
}
