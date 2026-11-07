package pt.ua.juryflow.importer;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pt.ua.juryflow.common.error.BadRequestException;

/** Reads the first sheet of an .xlsx file: a header row, then one student per row. Blank rows are ignored. */
@Component
class StudentSheetReader {

    static final int MAX_ROWS = 500;
    static final List<String> REQUIRED_COLUMNS = List.of("student_number", "full_name", "email", "username");

    List<ImportRow> read(InputStream input) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BadRequestException("The workbook has no sheets");
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

            Map<String, Integer> columns = readHeader(sheet.getRow(sheet.getFirstRowNum()), formatter, evaluator);
            List<ImportRow> rows = new ArrayList<>();
            for (int index = sheet.getFirstRowNum() + 1; index <= sheet.getLastRowNum(); index++) {
                Row sheetRow = sheet.getRow(index);
                if (sheetRow == null) {
                    continue;
                }
                ImportRow row = new ImportRow(
                        index + 1,
                        text(sheetRow, columns.get("student_number"), formatter, evaluator),
                        text(sheetRow, columns.get("full_name"), formatter, evaluator),
                        text(sheetRow, columns.get("email"), formatter, evaluator),
                        text(sheetRow, columns.get("username"), formatter, evaluator));
                if (isBlank(row)) {
                    continue;
                }
                if (rows.size() == MAX_ROWS) {
                    throw new BadRequestException("The file has more than " + MAX_ROWS + " student rows");
                }
                rows.add(row);
            }
            if (rows.isEmpty()) {
                throw new BadRequestException("The file contains no student rows");
            }
            return rows;
        } catch (IOException | RuntimeException ex) {
            if (ex instanceof BadRequestException badRequest) {
                throw badRequest;
            }
            throw new BadRequestException("The file is not a valid .xlsx workbook");
        }
    }

    private static Map<String, Integer> readHeader(Row header, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (header == null) {
            throw new BadRequestException("The first sheet is empty");
        }
        Map<String, Integer> columns = new HashMap<>();
        for (Cell cell : header) {
            String name = formatter.formatCellValue(cell, evaluator).trim().toLowerCase(Locale.ROOT).replace(' ', '_');
            if (!name.isEmpty()) {
                columns.putIfAbsent(name, cell.getColumnIndex());
            }
        }
        List<String> missing = REQUIRED_COLUMNS.stream().filter(column -> !columns.containsKey(column)).toList();
        if (!missing.isEmpty()) {
            throw new BadRequestException("Missing required column(s): " + String.join(", ", missing));
        }
        return columns;
    }

    private static String text(Row row, int column, DataFormatter formatter, FormulaEvaluator evaluator) {
        Cell cell = row.getCell(column);
        return cell == null ? "" : formatter.formatCellValue(cell, evaluator).trim();
    }

    private static boolean isBlank(ImportRow row) {
        return row.studentNumber().isEmpty() && row.fullName().isEmpty()
                && row.email().isEmpty() && row.username().isEmpty();
    }
}
