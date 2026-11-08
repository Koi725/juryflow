package pt.ua.juryflow.minutes;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/** Where PDFBox finds the text of a PDF: page, distance from the top edge in points, left edge, font size. */
final class PdfLayout {

    /** {@code top} grows downwards from the top edge of the page. */
    record Line(int page, float top, float left, float right, float fontSize, String text) {
    }

    final int pages;
    final float width;
    final float height;
    final List<Line> lines;

    private PdfLayout(int pages, float width, float height, List<Line> lines) {
        this.pages = pages;
        this.width = width;
        this.height = height;
        this.lines = lines;
    }

    static PdfLayout read(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDRectangle box = document.getPage(0).getMediaBox();
            List<Line> found = new ArrayList<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) throws IOException {
                    if (!text.isBlank()) {
                        TextPosition first = positions.get(0);
                        TextPosition last = positions.get(positions.size() - 1);
                        found.add(new Line(getCurrentPageNo(), first.getYDirAdj(), first.getXDirAdj(),
                                last.getXDirAdj() + last.getWidthDirAdj(), first.getFontSizeInPt(), text.trim()));
                    }
                    super.writeString(text, positions);
                }
            };
            stripper.setSortByPosition(true);
            stripper.getText(document);
            return new PdfLayout(document.getNumberOfPages(), box.getWidth(), box.getHeight(), found);
        }
    }

    /** The first line containing the text, in reading order; fails the test when there is none. */
    Line first(String text) {
        return lines.stream().filter(l -> squash(l.text()).contains(squash(text))).findFirst()
                .orElseThrow(() -> new AssertionError("no line contains '" + text + "'"));
    }

    Line last(String text) {
        return lines.stream().filter(l -> squash(l.text()).contains(squash(text))).reduce((a, b) -> b)
                .orElseThrow(() -> new AssertionError("no line contains '" + text + "'"));
    }

    /** PDFBox may put a space inside a kerned word ("S tudents"), so texts are compared without spaces. */
    static String squash(String text) {
        return text.replace(" ", "");
    }

    /** Position in reading order across pages: later pages are further down. */
    double depth(Line line) {
        return (line.page() - 1) * (double) height + line.top();
    }
}
