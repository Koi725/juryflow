package pt.ua.juryflow.importer.dto;

import java.util.List;

/**
 * Row-by-row import report. The import is all-or-nothing: {@code committed} is true only when this was not a dry run
 * and no row had an error. Otherwise nothing was written.
 */
public record ImportReport(
        boolean dryRun,
        boolean committed,
        int totalRows,
        int created,
        int skippedExisting,
        int errors,
        List<ImportRowResult> rows) {

    public static ImportReport of(boolean dryRun, List<ImportRowResult> rows) {
        int created = count(rows, ImportRowStatus.CREATED);
        int skipped = count(rows, ImportRowStatus.SKIPPED_EXISTING);
        int errors = count(rows, ImportRowStatus.ERROR);
        return new ImportReport(dryRun, !dryRun && errors == 0, rows.size(), created, skipped, errors, rows);
    }

    private static int count(List<ImportRowResult> rows, ImportRowStatus status) {
        return (int) rows.stream().filter(row -> row.status() == status).count();
    }
}
