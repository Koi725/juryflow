package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.StubServer;

class CriteriaServiceTest {

    private static final String CRITERIA = "{\"criteria\":[{\"id\":1,\"editionId\":7,\"name\":\"Report\",\"weight\":100,\"scaleMin\":0,\"scaleMax\":20,\"position\":1}],"
            + "\"totalWeight\":100,\"complete\":true,\"locked\":true}";
    private static final String ONE = "{\"id\":1,\"editionId\":7,\"name\":\"Report\",\"weight\":100,\"scaleMin\":0,\"scaleMax\":20,\"position\":1}";
    private static final CriterionRequest REQUEST = new CriterionRequest("Report", new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("20"), 1);

    @Test
    void readsCriteriaWithLockedFlag() {
        try (StubServer stub = new StubServer().on("GET", "/api/editions/7/criteria", 200, CRITERIA)) {
            CriteriaResponse response = new CriteriaService(stub.client()).get(7);
            assertThat(response.locked()).isTrue();
            assertThat(response.complete()).isTrue();
            assertThat(response.totalWeight()).isEqualByComparingTo("100");
            assertThat(response.criteria()).hasSize(1);
        }
    }

    @Test
    void createUpdateReplaceAllAndDelete() {
        try (StubServer stub = new StubServer()
                .on("POST", "/api/editions/7/criteria", 201, ONE)
                .on("PUT", "/api/editions/7/criteria/1", 200, ONE)
                .on("PUT", "/api/editions/7/criteria", 200, CRITERIA)
                .on("DELETE", "/api/editions/7/criteria/1", 204, null)) {
            CriteriaService service = new CriteriaService(stub.client());
            assertThat(service.create(7, REQUEST).name()).isEqualTo("Report");
            assertThat(stub.lastRequest().bodyText()).contains("\"scaleMax\":20", "\"weight\":100");
            service.update(7, 1, REQUEST);
            assertThat(stub.lastRequest().path()).isEqualTo("/api/editions/7/criteria/1");
            service.replaceAll(7, new CriteriaReplaceRequest(List.of(REQUEST)));
            assertThat(stub.lastRequest().path()).isEqualTo("/api/editions/7/criteria");
            assertThat(stub.lastRequest().bodyText()).startsWith("{\"criteria\":[{");
            service.delete(7, 1);
            assertThat(stub.lastRequest().method()).isEqualTo("DELETE");
        }
    }

    @Test
    void everyWriteCanAnswerCriteriaLocked() {
        String locked = "{\"code\":\"CRITERIA_LOCKED\",\"message\":\"locked\"}";
        try (StubServer stub = new StubServer()
                .on("POST", "/api/editions/7/criteria", 409, locked)
                .on("PUT", "/api/editions/7/criteria/1", 409, locked)
                .on("PUT", "/api/editions/7/criteria", 409, locked)
                .on("DELETE", "/api/editions/7/criteria/1", 409, locked)) {
            CriteriaService service = new CriteriaService(stub.client());
            List<ApiException> errors = List.of(
                    catchThrowableOfType(ApiException.class, () -> service.create(7, REQUEST)),
                    catchThrowableOfType(ApiException.class, () -> service.update(7, 1, REQUEST)),
                    catchThrowableOfType(ApiException.class, () -> service.replaceAll(7, new CriteriaReplaceRequest(List.of(REQUEST)))),
                    catchThrowableOfType(ApiException.class, () -> service.delete(7, 1)));
            assertThat(errors).allMatch(e -> e.hasCode("CRITERIA_LOCKED"));
        }
    }
}
