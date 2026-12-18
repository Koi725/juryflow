package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.MilestoneType;
import pt.ua.juryflow.client.support.StubServer;

class MilestoneServiceTest {

    private static final String MILESTONE = "{\"id\":4,\"editionId\":7,\"name\":\"Final\",\"description\":null,"
            + "\"deadline\":\"2027-01-10T23:59:00Z\",\"position\":2,\"type\":\"FINAL\"}";

    @Test
    void crudCallsUseTheEditionPaths() {
        MilestoneRequest request = new MilestoneRequest("Final", null, Instant.parse("2027-01-10T23:59:00Z"), 2, MilestoneType.FINAL);
        try (StubServer stub = new StubServer()
                .on("GET", "/api/editions/7/milestones", 200, "[" + MILESTONE + "]")
                .on("POST", "/api/editions/7/milestones", 201, MILESTONE)
                .on("PUT", "/api/editions/7/milestones/4", 200, MILESTONE)
                .on("DELETE", "/api/editions/7/milestones/4", 204, null)) {
            MilestoneService service = new MilestoneService(stub.client());
            assertThat(service.list(7).get(0).type()).isEqualTo(MilestoneType.FINAL);
            service.create(7, request);
            assertThat(stub.lastRequest().bodyText()).contains("\"deadline\":\"2027-01-10T23:59:00Z\"", "\"type\":\"FINAL\"");
            service.update(7, 4, request);
            assertThat(stub.lastRequest().method()).isEqualTo("PUT");
            service.delete(7, 4);
            assertThat(stub.lastRequest().method()).isEqualTo("DELETE");
            assertThat(stub.requests()).hasSize(4);
        }
    }

    @Test
    void secondFinalIsAConflict() {
        try (StubServer stub = new StubServer().on("POST", "/api/editions/7/milestones", 409, "{\"code\":\"CONFLICT\",\"message\":\"final exists\"}")) {
            ApiException error = catchThrowableOfType(ApiException.class, () -> new MilestoneService(stub.client())
                    .create(7, new MilestoneRequest("F2", null, Instant.now(), null, MilestoneType.FINAL)));
            assertThat(error.status()).isEqualTo(409);
        }
    }
}
