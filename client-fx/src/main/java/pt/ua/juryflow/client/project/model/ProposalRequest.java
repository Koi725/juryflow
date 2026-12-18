package pt.ua.juryflow.client.project.model;

import java.util.List;

/** Edit after "changes requested". */
public record ProposalRequest(
        String theme, String summary, List<Long> memberIds) {
}
