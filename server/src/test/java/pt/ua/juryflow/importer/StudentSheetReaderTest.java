package pt.ua.juryflow.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.common.error.BadRequestException;

class StudentSheetReaderTest {

    private final StudentSheetReader reader = new StudentSheetReader();

    private List<ImportRow> read(byte[] bytes) {
        return reader.read(new ByteArrayInputStream(bytes));
    }

    @Test
    void readsRowsWithExcelRowNumbers() {
        List<ImportRow> rows = read(XlsxFixture.students(List.of(
                XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"),
                XlsxFixture.row("2", "Rui", "rui@ua.pt", "rui"))));

        assertThat(rows).containsExactly(
                new ImportRow(2, "1", "Ana", "ana@ua.pt", "ana"),
                new ImportRow(3, "2", "Rui", "rui@ua.pt", "rui"));
    }

    @Test
    void columnsMayBeInAnyOrderWithExtrasAndLooseHeaderSpelling() {
        List<ImportRow> rows = read(XlsxFixture.students(
                List.of("Extra", "USERNAME", "Full Name", "e-mail ignored", "Email", "Student_Number"),
                List.of(List.of("x", "ana", "Ana Silva", "?", "ana@ua.pt", "100001"))));

        assertThat(rows).containsExactly(new ImportRow(2, "100001", "Ana Silva", "ana@ua.pt", "ana"));
    }

    @Test
    void numericCellsKeepTheirDigitsAndValuesAreTrimmed() {
        List<ImportRow> rows = read(XlsxFixture.students(List.of(
                List.of(98765, "  Ana  ", " ana@ua.pt ", "ana"))));

        assertThat(rows.get(0).studentNumber()).isEqualTo("98765");
        assertThat(rows.get(0).fullName()).isEqualTo("Ana");
        assertThat(rows.get(0).email()).isEqualTo("ana@ua.pt");
    }

    @Test
    void blankRowsAreSkippedButKeepTheirNumbering() {
        List<ImportRow> rows = read(XlsxFixture.students(List.of(
                XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"),
                XlsxFixture.row("", "", "", ""),
                XlsxFixture.row("2", "Rui", "rui@ua.pt", "rui"))));

        assertThat(rows).extracting(ImportRow::rowNumber).containsExactly(2, 4);
    }

    @Test
    void missingColumnsAreNamed() {
        assertThatThrownBy(() -> read(XlsxFixture.students(List.of("student_number", "email"), List.of())))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Missing required column(s): full_name, username");
    }

    @Test
    void emptyWorkbookAndEmptySheetAreRejected() throws Exception {
        assertThatThrownBy(() -> read(XlsxFixture.students(List.of())))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The file contains no student rows");

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.createSheet("empty");
            workbook.write(out);
            assertThatThrownBy(() -> read(out.toByteArray()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("The first sheet is empty");
        }
    }

    @Test
    void notAWorkbookIsRejected() {
        assertThatThrownBy(() -> read("plain text".getBytes()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("The file is not a valid .xlsx workbook");
    }

    @Test
    void tooManyRowsAreRejected() {
        List<List<?>> rows = new ArrayList<>();
        for (int i = 0; i <= StudentSheetReader.MAX_ROWS; i++) {
            rows.add(XlsxFixture.row("" + i, "Name", "n@ua.pt", "user" + i));
        }

        assertThatThrownBy(() -> read(XlsxFixture.students(rows)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("more than " + StudentSheetReader.MAX_ROWS);
    }
}
