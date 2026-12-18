package pt.ua.juryflow.client.grading.model;

import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;

/** Jury grading sheets and final grades. Blocking calls: run them in a background task. */
public class GradingService {

    private final ApiClient api;

    public GradingService(ApiClient api) {
        this.api = api;
    }

    public GradingSheetResponse sheet(long projectId) {
        return api.get("/api/projects/" + projectId + "/grading", GradingSheetResponse.class);
    }

    /** Saves the caller's scores without locking the sheet; empty cells are allowed. */
    public GradingSheetResponse saveScores(long projectId, ScoresRequest request) {
        return api.put("/api/projects/" + projectId + "/grading/scores", request, GradingSheetResponse.class);
    }

    /** Locks the caller's sheet; every cell is required. The last submission moves the project to GRADED. */
    public GradingSheetResponse submit(long projectId, ScoresRequest request) {
        return api.post("/api/projects/" + projectId + "/grading/submit", request, GradingSheetResponse.class);
    }

    public List<FinalGradeResponse> grades(long projectId) {
        return api.getList("/api/projects/" + projectId + "/grades", FinalGradeResponse.class);
    }
}
