package pt.ua.juryflow.client.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.StubServer;

class ComparisonServiceTest {

    @Test
    void readsOneEntryPerEditionIncludingNulls() {
        String body = "[{\"editionId\":1,\"academicYear\":\"2025/2026\",\"students\":10,"
                + "\"projects\":{\"total\":4,\"byState\":{\"PROPOSED\":1,\"GRADED\":3}},\"approvalRate\":0.75,"
                + "\"averageDaysToApproval\":3.25,\"averageFinalGrade\":14.37,"
                + "\"gradeDistribution\":[{\"label\":\"0-9.4\",\"count\":1},{\"label\":\"9.5-13.4\",\"count\":2}]},"
                + "{\"editionId\":2,\"academicYear\":\"2026/2027\",\"students\":0,\"projects\":{\"total\":0,\"byState\":{}},"
                + "\"approvalRate\":0,\"averageDaysToApproval\":null,\"averageFinalGrade\":null,\"gradeDistribution\":[]}]";
        try (StubServer stub = new StubServer().on("GET", "/api/courses/3/editions/comparison", 200, body)) {
            List<EditionComparisonResponse> result = new ComparisonService(stub.client()).compare(3);
            assertThat(result).hasSize(2);
            assertThat(result.get(0).projects().byState()).containsEntry("GRADED", 3L);
            assertThat(result.get(0).averageFinalGrade()).isEqualTo(14.37);
            assertThat(result.get(0).gradeDistribution().get(1).count()).isEqualTo(2);
            assertThat(result.get(1).averageFinalGrade()).isNull();
            assertThat(result.get(1).averageDaysToApproval()).isNull();
        }
    }

    @Test
    void unknownCourseIsNotFound() {
        try (StubServer stub = new StubServer().on("GET", "/api/courses/99/editions/comparison", 404, "{\"code\":\"NOT_FOUND\",\"message\":\"x\"}")) {
            ApiException error = catchThrowableOfType(ApiException.class, () -> new ComparisonService(stub.client()).compare(99));
            assertThat(error.status()).isEqualTo(404);
        }
    }
}
