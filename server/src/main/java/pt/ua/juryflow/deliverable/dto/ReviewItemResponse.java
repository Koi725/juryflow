package pt.ua.juryflow.deliverable.dto;

import pt.ua.juryflow.milestone.dto.MilestoneResponse;
import pt.ua.juryflow.project.dto.ProjectResponse;

public record ReviewItemResponse(ProjectResponse project, MilestoneResponse milestone, SubmissionResponse submission) {
}
