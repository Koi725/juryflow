package pt.ua.juryflow.client.deliverable.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeliverableValidationTest {

    @Test
    void acceptsPdfAndZip() {
        assertThat(DeliverableValidation.validateSubmission("report.pdf", 1000, "")).isEmpty();
        assertThat(DeliverableValidation.validateSubmission("CODE.ZIP", 1000, null)).isEmpty();
    }

    @Test
    void rejectsMissingWrongOversizedAndEmptyFiles() {
        assertThat(DeliverableValidation.validateSubmission("", 0, null)).containsOnlyKeys("file");
        assertThat(DeliverableValidation.validateSubmission(null, 0, null)).containsOnlyKeys("file");
        assertThat(DeliverableValidation.validateSubmission("a.docx", 10, null)).containsOnlyKeys("file");
        assertThat(DeliverableValidation.validateSubmission("a.pdf", 25L * 1024 * 1024 + 1, null)).containsOnlyKeys("file");
        assertThat(DeliverableValidation.validateSubmission("a.pdf", 25L * 1024 * 1024, null)).isEmpty();
        assertThat(DeliverableValidation.validateSubmission("a.pdf", 0, null)).containsOnlyKeys("file");
    }

    @Test
    void limitsNotes() {
        assertThat(DeliverableValidation.validateSubmission("a.pdf", 1, "n".repeat(500))).isEmpty();
        assertThat(DeliverableValidation.validateSubmission("a.pdf", 1, "n".repeat(501))).containsOnlyKeys("notes");
    }

    @Test
    void commentsNeedThreeToThousandCharacters() {
        assertThat(DeliverableValidation.validateComment("ab")).containsOnlyKeys("comment");
        assertThat(DeliverableValidation.validateComment("  ab ")).containsOnlyKeys("comment");
        assertThat(DeliverableValidation.validateComment(null)).containsOnlyKeys("comment");
        assertThat(DeliverableValidation.validateComment("abc")).isEmpty();
        assertThat(DeliverableValidation.validateComment("c".repeat(1000))).isEmpty();
        assertThat(DeliverableValidation.validateComment("c".repeat(1001))).containsOnlyKeys("comment");
    }
}
