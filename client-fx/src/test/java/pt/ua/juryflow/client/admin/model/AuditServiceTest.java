package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.model.PageResponse;
import pt.ua.juryflow.client.support.StubServer;

class AuditServiceTest {

    @Test
    void readsAPageOfLogins() {
        String body = "{\"items\":[{\"id\":1,\"userId\":null,\"username\":\"ghost\",\"success\":false,\"failureReason\":\"UNKNOWN_USER\","
                + "\"address\":\"10.0.0.1\",\"at\":\"2027-01-05T08:00:00Z\"}],\"page\":2,\"size\":20,\"totalElements\":41,\"totalPages\":3}";
        try (StubServer stub = new StubServer().on("GET", "/api/admin/audit/logins", 200, body)) {
            PageResponse<LoginAuditResponse> page = new AuditService(stub.client()).logins(2, 20);
            assertThat(stub.lastRequest().query()).isEqualTo("page=2&size=20");
            assertThat(page.totalPages()).isEqualTo(3);
            assertThat(page.items().get(0).userId()).isNull();
            assertThat(page.items().get(0).failureReason()).isEqualTo("UNKNOWN_USER");
            assertThat(page.items().get(0).at()).hasToString("2027-01-05T08:00:00Z");
        }
    }
}
