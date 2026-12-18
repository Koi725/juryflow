package pt.ua.juryflow.client.admin.model;

import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.model.MilestoneResponse;

/** Milestones of an edition (admin). Blocking calls: run them in a background task. */
public class MilestoneService {

    private final ApiClient api;

    public MilestoneService(ApiClient api) {
        this.api = api;
    }

    public List<MilestoneResponse> list(long editionId) {
        return api.getList("/api/editions/" + editionId + "/milestones", MilestoneResponse.class);
    }

    public MilestoneResponse create(long editionId, MilestoneRequest request) {
        return api.post("/api/editions/" + editionId + "/milestones", request, MilestoneResponse.class);
    }

    public MilestoneResponse update(long editionId, long milestoneId, MilestoneRequest request) {
        return api.put("/api/editions/" + editionId + "/milestones/" + milestoneId, request, MilestoneResponse.class);
    }

    public void delete(long editionId, long milestoneId) {
        api.delete("/api/editions/" + editionId + "/milestones/" + milestoneId);
    }
}
