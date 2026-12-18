package pt.ua.juryflow.client.deliverable.model;

import pt.ua.juryflow.client.common.model.MilestoneResponse;

/** One milestone of the project; {@code submission} is null until something is uploaded. */
public record DeliverableRowResponse(
        MilestoneResponse milestone, SubmissionResponse submission) {
}
