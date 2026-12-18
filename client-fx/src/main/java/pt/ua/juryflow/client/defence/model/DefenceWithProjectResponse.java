package pt.ua.juryflow.client.defence.model;

import pt.ua.juryflow.client.common.model.ProjectResponse;

public record DefenceWithProjectResponse(
        DefenceResponse defence, ProjectResponse project) {
}
