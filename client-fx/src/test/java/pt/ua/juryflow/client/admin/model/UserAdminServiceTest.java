package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.PageResponse;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.support.StubServer;

class UserAdminServiceTest {

    private static final String PROF = "{\"id\":2,\"username\":\"prof\",\"fullName\":\"P\",\"email\":\"p@x.pt\",\"role\":\"PROFESSOR\","
            + "\"admin\":true,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":true}";

    @Test
    void createsStudentsAndProfessors() {
        try (StubServer stub = new StubServer()
                .on("POST", "/api/users/students", 201, PROF.replace("PROFESSOR", "STUDENT"))
                .on("POST", "/api/users/professors", 201, PROF)) {
            UserAdminService service = new UserAdminService(stub.client());
            service.createStudent(new RegisterStudentRequest("stu", "secret123", "S", "s@x.pt", "123"));
            assertThat(stub.lastRequest().bodyText()).contains("\"studentNumber\":\"123\"", "\"username\":\"stu\"");
            UserResponse professor = service.createProfessor(new RegisterProfessorRequest("prof", "secret123", "P", "p@x.pt", true));
            assertThat(professor.mustChangePassword()).isTrue();
            assertThat(stub.lastRequest().bodyText()).contains("\"admin\":true");
        }
    }

    @Test
    void listSendsFiltersAndPaging() {
        String page = "{\"items\":[" + PROF + "],\"page\":1,\"size\":10,\"totalElements\":11,\"totalPages\":2}";
        try (StubServer stub = new StubServer().on("GET", "/api/users", 200, page)) {
            UserAdminService service = new UserAdminService(stub.client());
            PageResponse<UserResponse> result = service.list(Role.PROFESSOR, true, "ana m", 1, 10);
            assertThat(result.items()).hasSize(1);
            assertThat(result.totalPages()).isEqualTo(2);
            assertThat(stub.lastRequest().query()).isEqualTo("role=PROFESSOR&active=true&q=ana+m&page=1&size=10");
            service.list(null, null, "  ", 0, 20);
            assertThat(stub.lastRequest().query()).isEqualTo("page=0&size=20");
        }
    }

    @Test
    void getsDeactivatesAndReactivates() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/users/2", 200, PROF)
                .on("POST", "/api/users/2/deactivate", 200, PROF.replace("\"active\":true", "\"active\":false"))
                .on("POST", "/api/users/2/reactivate", 200, PROF)) {
            UserAdminService service = new UserAdminService(stub.client());
            assertThat(service.get(2).username()).isEqualTo("prof");
            assertThat(service.deactivate(2).active()).isFalse();
            assertThat(service.reactivate(2).active()).isTrue();
        }
    }

    @Test
    void setAdminSendsTheFlagAndMapsLastAdmin() {
        try (StubServer stub = new StubServer()
                .on("PUT", "/api/users/2/admin", 200, PROF)
                .on("PUT", "/api/users/3/admin", 409, "{\"code\":\"LAST_ADMIN\",\"message\":\"last\"}")) {
            UserAdminService service = new UserAdminService(stub.client());
            service.setAdmin(2, false);
            assertThat(stub.lastRequest().bodyText()).isEqualTo("{\"admin\":false}");
            ApiException error = catchThrowableOfType(ApiException.class, () -> service.setAdmin(3, false));
            assertThat(error.hasCode("LAST_ADMIN")).isTrue();
        }
    }

    @Test
    void duplicateUsernameIsAConflict() {
        try (StubServer stub = new StubServer().on("POST", "/api/users/students", 409, "{\"code\":\"CONFLICT\",\"message\":\"taken\"}")) {
            ApiException error = catchThrowableOfType(ApiException.class, () -> new UserAdminService(stub.client())
                    .createStudent(new RegisterStudentRequest("stu", "secret123", "S", "s@x.pt", "123")));
            assertThat(error.status()).isEqualTo(409);
        }
    }
}
