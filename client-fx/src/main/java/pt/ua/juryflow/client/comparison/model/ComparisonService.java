package pt.ua.juryflow.client.comparison.model;

import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;

/** Edition comparison of a course. Blocking calls: run them in a background task. */
public class ComparisonService {

    private final ApiClient api;

    public ComparisonService(ApiClient api) {
        this.api = api;
    }

    public List<EditionComparisonResponse> compare(long courseId) {
        return api.getList("/api/courses/" + courseId + "/editions/comparison", EditionComparisonResponse.class);
    }
}
