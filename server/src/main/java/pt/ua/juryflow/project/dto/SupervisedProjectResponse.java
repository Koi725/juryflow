package pt.ua.juryflow.project.dto;

/** A supervised project with what needs the supervisor's attention. */
public record SupervisedProjectResponse(ProjectResponse project, int awaitingReview, boolean needsDefence) {
}
