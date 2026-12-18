package pt.ua.juryflow.client.project.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProposalValidationTest {

    private static final String SUMMARY = "x".repeat(30);

    @Test
    void acceptsAValidProposal() {
        assertThat(ProposalValidation.validateProposal("Theme", SUMMARY, List.of(1L, 2L))).isEmpty();
        assertThat(ProposalValidation.validateProposal("T".repeat(120), "s".repeat(1500), List.of(1L, 2L, 3L, 4L, 5L))).isEmpty();
    }

    @Test
    void checksThemeAndSummaryLengths() {
        assertThat(ProposalValidation.validateProposal("abcd", SUMMARY, List.of(1L, 2L))).containsOnlyKeys("theme");
        assertThat(ProposalValidation.validateProposal("T".repeat(121), SUMMARY, List.of(1L, 2L))).containsOnlyKeys("theme");
        assertThat(ProposalValidation.validateProposal("Theme", "x".repeat(29), List.of(1L, 2L))).containsOnlyKeys("summary");
        assertThat(ProposalValidation.validateProposal("Theme", "x".repeat(1501), List.of(1L, 2L))).containsOnlyKeys("summary");
        assertThat(ProposalValidation.validateProposal("  ab  ", SUMMARY, List.of(1L, 2L))).containsOnlyKeys("theme");
        assertThat(ProposalValidation.validateProposal(null, null, List.of(1L, 2L))).containsOnlyKeys("theme", "summary");
    }

    @Test
    void checksGroupSize() {
        assertThat(ProposalValidation.validateProposal("Theme", SUMMARY, List.of(1L))).containsOnlyKeys("members");
        assertThat(ProposalValidation.validateProposal("Theme", SUMMARY, List.of(1L, 2L, 3L, 4L, 5L, 6L))).containsOnlyKeys("members");
        assertThat(ProposalValidation.validateProposal("Theme", SUMMARY, List.of(1L, 1L))).containsEntry("members",
                "A student appears twice in the group");
    }

    @Test
    void decisionNeedsACommentUnlessApproved() {
        assertThat(ProposalValidation.validateDecision(DecisionKind.APPROVE, "", 3L)).isEmpty();
        assertThat(ProposalValidation.validateDecision(DecisionKind.APPROVE, null, null)).containsOnlyKeys("supervisorId");
        assertThat(ProposalValidation.validateDecision(DecisionKind.REJECT, "four", null)).containsOnlyKeys("comment");
        assertThat(ProposalValidation.validateDecision(DecisionKind.REJECT, "fives", null)).isEmpty();
        assertThat(ProposalValidation.validateDecision(DecisionKind.REQUEST_CHANGES, null, null)).containsOnlyKeys("comment");
        assertThat(ProposalValidation.validateDecision(DecisionKind.REQUEST_CHANGES, "c".repeat(1001), null)).containsOnlyKeys("comment");
        assertThat(ProposalValidation.validateDecision(DecisionKind.REQUEST_CHANGES, "c".repeat(1000), null)).isEmpty();
    }
}
