package pt.ua.juryflow.client.admin.model;

import java.util.List;

/** The whole set; weights must add up to exactly 100. */
public record CriteriaReplaceRequest(
        List<CriterionRequest> criteria) {
}
