package pt.ua.juryflow.client.grading.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.StubServer;

class GradingServiceTest {

    private static final String SHEET = "{\"projectId\":5,\"projectTitle\":\"T\",\"projectState\":\"DEFENDED\","
            + "\"criteria\":[{\"id\":1,\"editionId\":2,\"name\":\"Report\",\"weight\":60,\"scaleMin\":0,\"scaleMax\":20},"
            + "{\"id\":2,\"editionId\":2,\"name\":\"Talk\",\"weight\":40.5,\"scaleMin\":0,\"scaleMax\":10}],"
            + "\"scale\":{\"min\":0,\"max\":20},\"students\":[{\"id\":9,\"fullName\":\"S\"}],"
            + "\"members\":[{\"member\":{\"id\":3,\"fullName\":\"J\"},\"submitted\":false,\"scores\":{\"9\":{\"1\":15.5,\"2\":null}}},"
            + "{\"member\":{\"id\":4,\"fullName\":\"K\"},\"submitted\":true,\"scores\":null}],\"callerId\":3,\"complete\":false}";

    private static ScoresRequest scores() {
        return new ScoresRequest(Map.of(9L, Map.of(1L, new BigDecimal("15.5"), 2L, new BigDecimal("8"))));
    }

    @Test
    void readsTheSheetWithNullScoresAndEmptyCells() {
        try (StubServer stub = new StubServer().on("GET", "/api/projects/5/grading", 200, SHEET)) {
            GradingSheetResponse sheet = new GradingService(stub.client()).sheet(5);
            assertThat(sheet.criteria()).hasSize(2);
            assertThat(sheet.criteria().get(1).weight()).isEqualByComparingTo("40.5");
            assertThat(sheet.members().get(0).scores().get(9L).get(1L)).isEqualByComparingTo("15.5");
            assertThat(sheet.members().get(0).scores().get(9L)).containsEntry(2L, null);
            assertThat(sheet.members().get(1).scores()).isNull();
            assertThat(sheet.members().get(1).submitted()).isTrue();
        }
    }

    @Test
    void savesWithPutAndSubmitsWithPost() {
        try (StubServer stub = new StubServer()
                .on("PUT", "/api/projects/5/grading/scores", 200, SHEET)
                .on("POST", "/api/projects/5/grading/submit", 200, SHEET)) {
            GradingService service = new GradingService(stub.client());
            service.saveScores(5, scores());
            assertThat(stub.lastRequest().method()).isEqualTo("PUT");
            assertThat(stub.lastRequest().bodyText()).startsWith("{\"scores\":{\"9\":{").contains("\"1\":15.5", "\"2\":8");
            service.submit(5, scores());
            assertThat(stub.lastRequest().method()).isEqualTo("POST");
            assertThat(stub.lastRequest().path()).isEqualTo("/api/projects/5/grading/submit");
        }
    }

    @Test
    void readsGradesWithMissingMemberGrades() {
        String body = "[{\"student\":{\"id\":9,\"fullName\":\"S\"},\"memberGrades\":[14.5,null,16],\"finalGrade\":15.25}]";
        try (StubServer stub = new StubServer().on("GET", "/api/projects/5/grades", 200, body)) {
            FinalGradeResponse grade = new GradingService(stub.client()).grades(5).get(0);
            assertThat(grade.memberGrades()).hasSize(3);
            assertThat(grade.memberGrades().get(1)).isNull();
            assertThat(grade.finalGrade()).isEqualByComparingTo("15.25");
        }
    }

    @Test
    void mapsAlreadySubmittedAndFieldErrors() {
        String body = "{\"code\":\"ALREADY_SUBMITTED\",\"message\":\"locked\"}";
        String invalid = "{\"code\":\"VALIDATION_FAILED\",\"message\":\"bad\",\"fieldErrors\":[{\"field\":\"9-1\",\"message\":\"out of range\"}]}";
        try (StubServer stub = new StubServer()
                .on("PUT", "/api/projects/5/grading/scores", 409, body)
                .on("POST", "/api/projects/5/grading/submit", 400, invalid)) {
            GradingService service = new GradingService(stub.client());
            assertThat(catchThrowableOfType(ApiException.class, () -> service.saveScores(5, scores())).hasCode("ALREADY_SUBMITTED")).isTrue();
            ApiException error = catchThrowableOfType(ApiException.class, () -> service.submit(5, scores()));
            assertThat(error.fieldErrors()).containsEntry("9-1", "out of range");
        }
    }
}
