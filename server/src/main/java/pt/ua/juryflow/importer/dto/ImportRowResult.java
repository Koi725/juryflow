package pt.ua.juryflow.importer.dto;

/**
 * Outcome of one spreadsheet row. {@code rowNumber} is the 1-based Excel row.
 * {@code initialPassword} is set only for accounts really created, and is shown once.
 */
public record ImportRowResult(
        int rowNumber,
        String studentNumber,
        String username,
        ImportRowStatus status,
        String message,
        String initialPassword) {
}
