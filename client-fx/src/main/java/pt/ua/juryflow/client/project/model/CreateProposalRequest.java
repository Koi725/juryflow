package pt.ua.juryflow.client.project.model;

import java.util.List;

public record CreateProposalRequest(
        Long editionId, String theme, String summary, List<Long> memberIds) {
}
