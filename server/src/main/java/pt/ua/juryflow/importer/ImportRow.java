package pt.ua.juryflow.importer;

/** One data row read from the spreadsheet, values trimmed (empty string when the cell is blank). */
record ImportRow(int rowNumber, String studentNumber, String fullName, String email, String username) {
}
