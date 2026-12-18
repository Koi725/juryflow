package pt.ua.juryflow.client.deliverable.model;

import pt.ua.juryflow.client.common.model.MilestoneResponse;
import pt.ua.juryflow.client.common.model.ProjectResponse;

public record ReviewItemResponse(
        ProjectResponse project, MilestoneResponse milestone, SubmissionResponse submission) {
}
