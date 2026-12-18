package pt.ua.juryflow.client.defence.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.StubServer;

class DefenceServiceTest {

    private static final String DEFENCE = "{\"projectId\":5,\"startsAt\":\"2027-01-20T10:30:00Z\",\"room\":\"B101\","
            + "\"durationMin\":60,\"jury\":[{\"id\":1,\"fullName\":\"A\"},{\"id\":2,\"fullName\":\"B\"},{\"id\":3,\"fullName\":\"C\"}]}";
    private static final String SESSION = "{\"projectId\":5,\"attendance\":[{\"person\":{\"id\":9,\"fullName\":\"S\"},"
            + "\"role\":\"STUDENT\",\"present\":true}],\"times\":[{\"party\":\"Group\",\"plannedMin\":30,\"usedMin\":28}],"
            + "\"behaviour\":[{\"student\":{\"id\":9,\"fullName\":\"S\"},\"note\":\"ok\"}],\"closed\":false}";

    @Test
    void schedulesWithPutAndSendsTheBody() {
        try (StubServer stub = new StubServer().on("PUT", "/api/projects/5/defence", 200, DEFENCE)) {
            DefenceResponse defence = new DefenceService(stub.client())
                    .schedule(5, new ScheduleDefenceRequest("2027-01-20", "10:30", "B101", 60, List.of(1L, 2L, 3L)));
            assertThat(defence.room()).isEqualTo("B101");
            assertThat(defence.jury()).hasSize(3);
            assertThat(stub.lastRequest().method()).isEqualTo("PUT");
            assertThat(stub.lastRequest().bodyText()).contains("\"date\":\"2027-01-20\"", "\"juryIds\":[1,2,3]", "\"durationMin\":60");
        }
    }

    @Test
    void getIsEmptyOn204AndPresentOn200() {
        try (StubServer stub = new StubServer()
                .on("GET", "/api/projects/5/defence", 200, DEFENCE)
                .on("GET", "/api/projects/6/defence", 204, null)) {
            DefenceService service = new DefenceService(stub.client());
            assertThat(service.get(5)).isPresent();
            assertThat(service.get(6)).isEmpty();
        }
    }

    @Test
    void listsAllAndJuryDefences() {
        String list = "[{\"defence\":" + DEFENCE + ",\"project\":null}]";
        try (StubServer stub = new StubServer()
                .on("GET", "/api/defences", 200, list)
                .on("GET", "/api/defences/jury", 200, "[]")) {
            DefenceService service = new DefenceService(stub.client());
            assertThat(service.all()).hasSize(1);
            assertThat(service.all().get(0).defence().projectId()).isEqualTo(5L);
            assertThat(service.jury()).isEmpty();
        }
    }

    @Test
    void readsSavesAndClosesTheSession() {
        String closed = SESSION.replace("\"closed\":false", "\"closed\":true");
        SessionRequest request = new SessionRequest(
                List.of(new SessionRequest.Attendance(9L, ParticipantRole.STUDENT, true)),
                List.of(new SessionRequest.Time("Group", 30, 28)),
                List.of(new SessionRequest.Behaviour(9L, "ok")));
        try (StubServer stub = new StubServer()
                .on("GET", "/api/projects/5/session", 200, SESSION)
                .on("PUT", "/api/projects/5/session", 200, SESSION)
                .on("POST", "/api/projects/5/session/close", 200, closed)) {
            DefenceService service = new DefenceService(stub.client());
            assertThat(service.session(5).attendance().get(0).role()).isEqualTo(ParticipantRole.STUDENT);
            assertThat(service.saveSession(5, request).closed()).isFalse();
            assertThat(stub.lastRequest().method()).isEqualTo("PUT");
            assertThat(stub.lastRequest().bodyText()).contains("\"personId\":9", "\"role\":\"STUDENT\"", "\"usedMin\":28");
            assertThat(service.closeSession(5, request).closed()).isTrue();
            assertThat(stub.lastRequest().method()).isEqualTo("POST");
        }
    }

    @Test
    void mapsJuryDoubleBookedAndSessionClosed() {
        try (StubServer stub = new StubServer()
                .on("PUT", "/api/projects/5/defence", 409, "{\"code\":\"JURY_DOUBLE_BOOKED\",\"message\":\"busy\"}")
                .on("PUT", "/api/projects/5/session", 409, "{\"code\":\"SESSION_CLOSED\",\"message\":\"closed\"}")) {
            DefenceService service = new DefenceService(stub.client());
            ApiException booked = catchThrowableOfType(ApiException.class, () -> service.schedule(5,
                    new ScheduleDefenceRequest("2027-01-20", "10:30", "B101", 60, List.of(1L, 2L, 3L))));
            assertThat(booked.status()).isEqualTo(409);
            assertThat(booked.hasCode("JURY_DOUBLE_BOOKED")).isTrue();
            ApiException closed = catchThrowableOfType(ApiException.class,
                    () -> service.saveSession(5, new SessionRequest(List.of(), List.of(), List.of())));
            assertThat(closed.hasCode("SESSION_CLOSED")).isTrue();
        }
    }
}
