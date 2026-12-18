package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.StubServer;

class EditionAdminServiceTest {

    private static final String EDITION = "{\"id\":7,\"courseId\":3,\"courseCode\":\"PTDA\",\"courseName\":\"Projeto\",\"academicYear\":\"2026/2027\"}";

    @Test
    void managesCourses() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/courses", 200, "[{\"id\":3,\"code\":\"PTDA\",\"name\":\"Projeto\"}]")
                .on("POST", "/api/courses", 201, "{\"id\":4,\"code\":\"X\",\"name\":\"Y\"}")
                .on("PUT", "/api/courses/4", 200, "{\"id\":4,\"code\":\"X2\",\"name\":\"Y\"}")) {
            EditionAdminService service = new EditionAdminService(stub.client());
            assertThat(service.courses()).hasSize(1);
            assertThat(service.createCourse(new CourseRequest("X", "Y")).id()).isEqualTo(4L);
            assertThat(stub.lastRequest().bodyText()).contains("\"code\":\"X\"", "\"name\":\"Y\"");
            assertThat(service.updateCourse(4, new CourseRequest("X2", "Y")).code()).isEqualTo("X2");
            assertThat(stub.lastRequest().method()).isEqualTo("PUT");
        }
    }

    @Test
    void managesEditions() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/courses/3/editions", 200, "[" + EDITION + "]")
                .on("POST", "/api/courses/3/editions", 201, EDITION)
                .on("PUT", "/api/editions/7", 200, EDITION)
                .on("DELETE", "/api/editions/7", 204, null)) {
            EditionAdminService service = new EditionAdminService(stub.client());
            assertThat(service.editions(3).get(0).label()).isEqualTo("PTDA 2026/2027");
            service.createEdition(3, new EditionRequest("2026/2027"));
            assertThat(stub.lastRequest().bodyText()).isEqualTo("{\"academicYear\":\"2026/2027\"}");
            service.updateEdition(7, new EditionRequest("2026/2027"));
            assertThat(stub.lastRequest().method()).isEqualTo("PUT");
            service.deleteEdition(7);
            assertThat(stub.lastRequest().method()).isEqualTo("DELETE");
            assertThat(stub.lastRequest().path()).isEqualTo("/api/editions/7");
        }
    }

    @Test
    void deleteOfANonEmptyEditionIsEditionNotEmpty() {
        try (StubServer stub = new StubServer().on("DELETE", "/api/editions/7", 409, "{\"code\":\"EDITION_NOT_EMPTY\",\"message\":\"has data\"}")) {
            ApiException error = catchThrowableOfType(ApiException.class, () -> new EditionAdminService(stub.client()).deleteEdition(7));
            assertThat(error.hasCode("EDITION_NOT_EMPTY")).isTrue();
            assertThat(error.status()).isEqualTo(409);
        }
    }

    @Test
    void enrolsAndUnenrols() {
        String user = "{\"id\":9,\"username\":\"u\",\"fullName\":\"S\",\"email\":\"e@x.pt\",\"role\":\"STUDENT\",\"admin\":false,\"active\":true,\"studentNumber\":\"1\",\"mustChangePassword\":false}";
        try (StubServer stub = new StubServer()
                .on("GET", "/api/editions/7/students", 200, "[" + user + "]")
                .on("POST", "/api/editions/7/students", 200, "{\"enrolled\":[9],\"alreadyEnrolled\":[10]}")
                .on("DELETE", "/api/editions/7/students/9", 204, null)) {
            EditionAdminService service = new EditionAdminService(stub.client());
            assertThat(service.students(7).get(0).isStudent()).isTrue();
            EnrolmentResult result = service.enrol(7, List.of(9L, 10L));
            assertThat(stub.lastRequest().bodyText()).isEqualTo("{\"studentIds\":[9,10]}");
            assertThat(result.enrolled()).containsExactly(9L);
            assertThat(result.alreadyEnrolled()).containsExactly(10L);
            service.unenrol(7, 9);
            assertThat(stub.lastRequest().path()).isEqualTo("/api/editions/7/students/9");
        }
    }
}
