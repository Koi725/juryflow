package pt.ua.juryflow.client.admin.model;

import java.util.List;

public record ImportReport(
        boolean dryRun, boolean committed, int totalRows, int created, int skippedExisting, int errors,
        List<ImportRowResult> rows) {
}
