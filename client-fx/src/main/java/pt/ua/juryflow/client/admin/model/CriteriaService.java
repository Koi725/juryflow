package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Grading criteria of an edition (admin). Blocking calls: run them in a background task. */
public class CriteriaService {

    private final ApiClient api;

    public CriteriaService(ApiClient api) {
        this.api = api;
    }

    /** The criteria with the weight total, {@code complete} and {@code locked}. */
    public CriteriaResponse get(long editionId) {
        return api.get("/api/editions/" + editionId + "/criteria", CriteriaResponse.class);
    }

    /** 409 CRITERIA_LOCKED once a jury sheet of the edition was submitted. */
    public CriterionResponse create(long editionId, CriterionRequest request) {
        return api.post("/api/editions/" + editionId + "/criteria", request, CriterionResponse.class);
    }

    public CriterionResponse update(long editionId, long criterionId, CriterionRequest request) {
        return api.put("/api/editions/" + editionId + "/criteria/" + criterionId, request, CriterionResponse.class);
    }

    /** Replaces the whole set; the weights must add up to exactly 100. */
    public CriteriaResponse replaceAll(long editionId, CriteriaReplaceRequest request) {
        return api.put("/api/editions/" + editionId + "/criteria", request, CriteriaResponse.class);
    }

    public void delete(long editionId, long criterionId) {
        api.delete("/api/editions/" + editionId + "/criteria/" + criterionId);
    }
}
