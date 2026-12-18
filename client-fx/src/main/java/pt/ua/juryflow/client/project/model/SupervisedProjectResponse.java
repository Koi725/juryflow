package pt.ua.juryflow.client.project.model;

import pt.ua.juryflow.client.common.model.ProjectResponse;

public record SupervisedProjectResponse(
        ProjectResponse project, int awaitingReview, boolean needsDefence) {
}
