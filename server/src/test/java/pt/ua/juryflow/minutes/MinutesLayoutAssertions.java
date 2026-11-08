package pt.ua.juryflow.minutes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

/** The layout promises of the minutes PDF, checked with text positions. Shared by the unit and integration tests. */
final class MinutesLayoutAssertions {

    private static final float A4_WIDTH = 595.28f;
    private static final float A4_HEIGHT = 841.89f;
    /** The renderer's page margin. */
    private static final float MARGIN = 50;

    private MinutesLayoutAssertions() {
    }

    static void assertLayout(PdfLayout pdf, int maxPages) {
        // A4 portrait
        assertThat(pdf.width).isCloseTo(A4_WIDTH, org.assertj.core.data.Offset.offset(1f));
        assertThat(pdf.height).isCloseTo(A4_HEIGHT, org.assertj.core.data.Offset.offset(1f));
        assertThat(pdf.pages).as("page count").isBetween(1, maxPages);

        // the title is the first and the biggest text of page 1, inside the top margin area
        PdfLayout.Line title = pdf.first("Defence minutes");
        assertThat(title.page()).isEqualTo(1);
        assertThat(title.top()).as("title distance from the top edge").isBetween(MARGIN, MARGIN + 40);
        List<PdfLayout.Line> firstPage = pdf.lines.stream().filter(l -> l.page() == 1).toList();
        assertThat(firstPage.stream().mapToDouble(PdfLayout.Line::top).min().orElseThrow()).isEqualTo(title.top());
        assertThat(firstPage.stream().mapToDouble(PdfLayout.Line::fontSize).max().orElseThrow())
                .isEqualTo(title.fontSize());

        // sections follow each other: session record, then scores, then the final grades table
        String[] order = {"Students", "Attendance", "Time used", "Behaviour notes", "Scores per criterion",
                "Final grades", "Signatures"};
        double previous = -1;
        for (String heading : order) {
            double depth = pdf.depth(pdf.first(heading));
            assertThat(depth).as("'%s' comes after the previous section", heading).isGreaterThan(previous);
            previous = depth;
        }
        PdfLayout.Line finalGrades = pdf.first("Final grades");
        PdfLayout.Line behaviour = pdf.first("Behaviour notes");
        assertThat(pdf.depth(finalGrades)).isGreaterThan(pdf.depth(behaviour));
        PdfLayout.Line tableHeader = pdf.lines.stream()
                .filter(l -> pdf.depth(l) > pdf.depth(finalGrades) && PdfLayout.squash(l.text()).contains("Finalgrade"))
                .findFirst().orElseThrow(() -> new AssertionError("no 'Final grade' column header after the heading"));
        assertThat(pdf.depth(tableHeader)).isGreaterThan(pdf.depth(finalGrades));

        // signature lines: on the last page, in the bottom quarter, and below everything else
        List<PdfLayout.Line> signatureLines = pdf.lines.stream().filter(l -> l.text().contains("______")).toList();
        assertThat(signatureLines).as("signature lines").isNotEmpty();
        for (PdfLayout.Line line : signatureLines) {
            assertThat(line.page()).as("signature lines are on the last page").isEqualTo(pdf.pages);
            assertThat(line.top()).as("signature line distance from the top edge")
                    .isGreaterThan(pdf.height * 0.75f).isLessThan(pdf.height - MARGIN + 5);
        }
        double highestSignatureLine = signatureLines.stream().mapToDouble(PdfLayout.Line::top).min().orElseThrow();
        PdfLayout.Line signaturesHeading = pdf.last("Signatures");
        assertThat((double) signaturesHeading.top()).isLessThan(highestSignatureLine);
        pdf.lines.stream().filter(l -> l.page() == pdf.pages && l != signaturesHeading
                        && !l.text().contains("______") && !l.text().contains("(jury)") && !l.text().contains("(supervisor)"))
                .forEach(l -> assertThat((double) l.top()).as("'%s' stays above the signature block", l.text())
                        .isLessThan(signaturesHeading.top()));

        // everything stays inside the page margins
        for (PdfLayout.Line line : pdf.lines) {
            assertThat(line.left()).as(line.text()).isGreaterThanOrEqualTo(MARGIN - 1);
            assertThat(line.right()).as(line.text()).isLessThanOrEqualTo(pdf.width - MARGIN + 1);
        }
    }
}
