package pt.ua.juryflow.defence.dto;

import pt.ua.juryflow.project.dto.ProjectResponse;

public record DefenceWithProjectResponse(DefenceResponse defence, ProjectResponse project) {
}
