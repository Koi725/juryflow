package pt.ua.juryflow.client.minutes.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.Map;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.api.DownloadedFile;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.support.StubServer;

class MinutesServiceTest {

    private static String minutes(String state, boolean official) {
        return "{\"projectId\":5,\"projectState\":\"" + state + "\",\"projectTitle\":\"T\",\"course\":\"PTDA\",\"academicYear\":\"2026/2027\","
                + "\"startsAt\":\"2027-01-20T10:30:00Z\",\"room\":\"B1\",\"durationMin\":60,\"supervisor\":{\"id\":1,\"fullName\":\"Sup\"},"
                + "\"jury\":[{\"id\":2,\"fullName\":\"J\"}],\"students\":[{\"id\":9,\"fullName\":\"S\",\"studentNumber\":\"1\"}],"
                + "\"attendance\":[],\"times\":[],\"behaviour\":[],\"criteria\":[],\"finals\":[],\"scaleMax\":20,\"official\":" + official + "}";
    }

    @Test
    void readsTheMinutes() {
        try (StubServer stub = new StubServer().on("GET", "/api/projects/5/minutes", 200, minutes("DEFENDED", false))) {
            MinutesResponse minutes = new MinutesService(stub.client()).get(5);
            assertThat(minutes.official()).isFalse();
            assertThat(minutes.projectState()).isEqualTo(WorkflowState.DEFENDED);
            assertThat(minutes.students().get(0).studentNumber()).isEqualTo("1");
        }
    }

    @Test
    void downloadsThePdfWithTheServerNameOrAFallback() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/projects/5/minutes.pdf", 200, "%PDF-1", Map.of("Content-Disposition", "attachment; filename=\"minutes-ptda.pdf\"", "Content-Type", "application/pdf"))
                .on("GET", "/api/projects/6/minutes.pdf", 200, "%PDF-2", Map.of("Content-Type", "application/pdf"))) {
            MinutesService service = new MinutesService(stub.client());
            DownloadedFile named = service.pdf(5);
            assertThat(named.fileName()).isEqualTo("minutes-ptda.pdf");
            assertThat(new String(named.content())).isEqualTo("%PDF-1");
            assertThat(service.pdf(6).fileName()).isEqualTo("minutes-6.pdf");
        }
    }

    @Test
    void closesWithPostAndNoBodyAndReadsTheOfficialMinutes() {
        try (StubServer stub = new StubServer().on("POST", "/api/projects/5/close", 200, minutes("CLOSED", true))) {
            MinutesResponse minutes = new MinutesService(stub.client()).close(5);
            assertThat(minutes.official()).isTrue();
            assertThat(minutes.projectState()).isEqualTo(WorkflowState.CLOSED);
            assertThat(stub.lastRequest().method()).isEqualTo("POST");
        }
    }

    @Test
    void mapsMinutesNotAvailableAndIllegalClose() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/projects/5/minutes", 409, "{\"code\":\"MINUTES_NOT_AVAILABLE\",\"message\":\"later\"}")
                .on("POST", "/api/projects/5/close", 409, "{\"code\":\"ILLEGAL_TRANSITION\",\"message\":\"no\"}")) {
            MinutesService service = new MinutesService(stub.client());
            assertThat(catchThrowableOfType(ApiException.class, () -> service.get(5)).hasCode("MINUTES_NOT_AVAILABLE")).isTrue();
            assertThat(catchThrowableOfType(ApiException.class, () -> service.close(5)).hasCode("ILLEGAL_TRANSITION")).isTrue();
        }
    }
}
