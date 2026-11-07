package pt.ua.juryflow.deliverable;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeliverableFileNameTest {

    @Test
    void pathsAreRemoved() {
        assertThat(DeliverableService.cleanFileName("../../etc/passwd.pdf")).isEqualTo("passwd.pdf");
        assertThat(DeliverableService.cleanFileName("C:\\Users\\ana\\report.pdf")).isEqualTo("report.pdf");
        assertThat(DeliverableService.cleanFileName("folder/sub/final.zip")).isEqualTo("final.zip");
    }

    @Test
    void controlAndHeaderBreakingCharactersAreRemoved() {
        assertThat(DeliverableService.cleanFileName("re\r\nport\".pdf")).isEqualTo("report.pdf");
        assertThat(DeliverableService.cleanFileName("a<b>c|d?e*.zip")).isEqualTo("abcde.zip");
    }

    @Test
    void normalNamesWithSpacesAndAccentsSurvive() {
        assertThat(DeliverableService.cleanFileName(" relatório final v2.pdf ")).isEqualTo("relatório final v2.pdf");
    }

    @Test
    void missingNamesBecomeEmptyAndLongNamesAreCut() {
        assertThat(DeliverableService.cleanFileName(null)).isEmpty();
        assertThat(DeliverableService.cleanFileName("/")).isEmpty();
        assertThat(DeliverableService.cleanFileName("a".repeat(300) + ".pdf")).hasSize(255).endsWith(".pdf");
    }
}
