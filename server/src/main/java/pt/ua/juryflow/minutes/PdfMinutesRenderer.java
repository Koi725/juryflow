package pt.ua.juryflow.minutes;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pt.ua.juryflow.defence.dto.SessionResponse;
import pt.ua.juryflow.grading.dto.CriterionSummaryResponse;
import pt.ua.juryflow.grading.dto.FinalGradeResponse;
import pt.ua.juryflow.minutes.dto.MinutesResponse;
import pt.ua.juryflow.user.dto.PersonRef;

/** Draws the minutes with OpenPDF. */
@Component
public class PdfMinutesRenderer {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
    private static final Font HEADING = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
    private static final Font BODY = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    /** Space kept free between the last content and the signature block. */
    private static final float SIGNATURE_GAP = 12;
    private static final Font NOTE = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9);

    public byte[] render(MinutesResponse minutes) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 50, 50);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            document.addTitle("Defence minutes - " + minutes.projectTitle());
            document.open();
            write(document, writer, minutes);
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not create the minutes PDF", ex);
        }
        return out.toByteArray();
    }

    private void write(Document document, PdfWriter writer, MinutesResponse m) throws DocumentException {
        document.add(new Paragraph("Defence minutes", TITLE));
        if (!m.official()) {
            document.add(new Paragraph("DRAFT - the grades are not final until every jury member has submitted.", NOTE));
        }
        document.add(spacer());

        PdfPTable facts = table(2, 25, 75);
        fact(facts, "Course", m.course());
        fact(facts, "Edition", m.academicYear());
        fact(facts, "Project", m.projectTitle());
        fact(facts, "Defence", WHEN.format(m.startsAt()) + ", " + m.room() + " (" + m.durationMin() + " min)");
        fact(facts, "Supervisor", m.supervisor() == null ? "-" : m.supervisor().fullName());
        fact(facts, "Jury", names(m.jury()));
        document.add(facts);

        heading(document, "Students");
        PdfPTable students = table(2, 25, 75);
        header(students, "Number", "Name");
        m.students().forEach(s -> row(students, s.studentNumber(), s.fullName()));
        document.add(students);

        heading(document, "Attendance");
        PdfPTable attendance = table(3, 50, 25, 25);
        header(attendance, "Person", "Role", "Present");
        for (SessionResponse.Attendance a : m.attendance()) {
            row(attendance, a.person().fullName(), a.role().name(), a.present() ? "Yes" : "No");
        }
        document.add(attendance);

        heading(document, "Time used");
        PdfPTable times = table(3, 50, 25, 25);
        header(times, "Party", "Planned (min)", "Used (min)");
        m.times().forEach(t -> row(times, t.party(), String.valueOf(t.plannedMin()), String.valueOf(t.usedMin())));
        document.add(times);

        heading(document, "Behaviour notes");
        for (SessionResponse.Behaviour b : m.behaviour()) {
            document.add(new Paragraph(b.student().fullName() + ": " + (b.note().isBlank() ? "-" : b.note()), BODY));
        }

        heading(document, "Scores per criterion (average of the jury, raw scores)");
        writeCriteria(document, m.criteria(), m.students());

        heading(document, "Final grades (0 to " + plain(m.scaleMax()) + ")");
        PdfPTable finals = table(2, 60, 40);
        header(finals, "Student", "Final grade");
        for (FinalGradeResponse f : m.finals()) {
            row(finals, f.student().fullName(), f.finalGrade() == null ? "-" : plain(f.finalGrade()));
        }
        document.add(finals);

        writeSignatures(document, writer, m);
    }

    /**
     * The signature block sits at the bottom margin of the last page, so the printed page has room to sign. When
     * what is already on the page leaves no room for it, it goes on a new page of its own.
     */
    private void writeSignatures(Document document, PdfWriter writer, MinutesResponse m) throws DocumentException {
        PdfPTable block = new PdfPTable(2);
        block.setTotalWidth(document.right() - document.left());
        PdfPCell title = new PdfPCell(new Phrase("Signatures", HEADING));
        title.setColspan(2);
        title.setBorder(Rectangle.NO_BORDER);
        title.setPaddingLeft(0);
        block.addCell(title);
        m.jury().forEach(j -> block.addCell(signature(j.fullName() + " (jury)")));
        if (m.supervisor() != null) {
            block.addCell(signature(m.supervisor().fullName() + " (supervisor)"));
        }
        block.completeRow();

        float top = document.bottom() + block.calculateHeights(true);
        if (writer.getVerticalPosition(true) - SIGNATURE_GAP < top) {
            document.newPage();
            writer.setPageEmpty(false);
        }
        block.writeSelectedRows(0, -1, document.left(), top, writer.getDirectContent());
    }

    private void writeCriteria(Document document, List<CriterionSummaryResponse> criteria, List<MinutesResponse.StudentLine> students)
            throws DocumentException {
        if (criteria.isEmpty()) {
            document.add(new Paragraph("-", BODY));
            return;
        }
        PdfPTable table = new PdfPTable(2 + students.size());
        table.setWidthPercentage(100);
        header(table, headerCells(students));
        for (CriterionSummaryResponse criterion : criteria) {
            table.addCell(cell(criterion.name(), BODY));
            table.addCell(cell(plain(criterion.weight()) + "%", BODY));
            for (CriterionSummaryResponse.StudentAverage average : criterion.averages()) {
                table.addCell(cell(average.average() == null ? "-" : plain(average.average()), BODY));
            }
        }
        document.add(table);
    }

    private static String[] headerCells(List<MinutesResponse.StudentLine> students) {
        return java.util.stream.Stream.concat(
                        java.util.stream.Stream.of("Criterion", "Weight"),
                        students.stream().map(MinutesResponse.StudentLine::fullName))
                .toArray(String[]::new);
    }

    // ---- small layout helpers -------------------------------------------------------------------

    private static Paragraph spacer() {
        return new Paragraph(" ", BODY);
    }

    private static void heading(Document document, String text) throws DocumentException {
        Paragraph paragraph = new Paragraph(text, HEADING);
        paragraph.setSpacingBefore(12);
        paragraph.setSpacingAfter(4);
        document.add(paragraph);
    }

    private static PdfPTable table(int columns, float... widths) throws DocumentException {
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        table.setWidths(widths);
        return table;
    }

    private static void fact(PdfPTable table, String label, String value) {
        table.addCell(cell(label, BOLD));
        table.addCell(cell(value, BODY));
    }

    private static void header(PdfPTable table, String... labels) {
        for (String label : labels) {
            PdfPCell cell = cell(label, BOLD);
            cell.setBackgroundColor(new java.awt.Color(230, 230, 230));
            table.addCell(cell);
        }
    }

    private static void row(PdfPTable table, String... values) {
        for (String value : values) {
            table.addCell(cell(value, BODY));
        }
    }

    private static PdfPCell cell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setPadding(4);
        return cell;
    }

    private static PdfPCell signature(String name) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPaddingTop(28);
        cell.setPaddingBottom(8);
        cell.addElement(new Paragraph("______________________________", BODY));
        Paragraph label = new Paragraph(name, BODY);
        label.setAlignment(Element.ALIGN_LEFT);
        cell.addElement(label);
        return cell;
    }

    private static String names(List<PersonRef> people) {
        return people.stream().map(PersonRef::fullName).collect(Collectors.joining(", "));
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
