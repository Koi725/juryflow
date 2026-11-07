package pt.ua.juryflow.deliverable.dto;

import pt.ua.juryflow.milestone.dto.MilestoneResponse;

/** One row per milestone of the project's edition, with the submission if there is one. */
public record DeliverableRowResponse(MilestoneResponse milestone, SubmissionResponse submission) {
}
