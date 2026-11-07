import { ValidationError } from "@/services/common/service-errors";
import { isValidEmail, isValidStudentNumber, isValidUsername } from "@/services/student/student-validation";
import type { ImportReport, ImportRowResult, Student } from "@/types/student/student-types";

export type Matrix = string[][];

/** Reads the first sheet of an .xlsx file as rows of strings. Injected so tests do not need a browser worker. */
export type XlsxReader = (file: Blob) => Promise<Matrix>;

/** Same columns as the backend importer. */
export const REQUIRED_COLUMNS = ["student_number", "full_name", "email", "username"] as const;
type Column = (typeof REQUIRED_COLUMNS)[number];

/** Minimal CSV parser: comma or semicolon separated, double quotes, doubled quotes as escape. */
export function parseCsv(text: string): Matrix {
  const clean = text.replace(/^﻿/, "");
  const firstLine = clean.split(/\r?\n/, 1)[0] ?? "";
  const delimiter = firstLine.split(";").length > firstLine.split(",").length ? ";" : ",";

  const rows: Matrix = [];
  let row: string[] = [];
  let cell = "";
  let quoted = false;

  for (let i = 0; i < clean.length; i += 1) {
    const char = clean[i];
    if (quoted) {
      if (char === '"' && clean[i + 1] === '"') {
        cell += '"';
        i += 1;
      } else if (char === '"') {
        quoted = false;
      } else {
        cell += char;
      }
    } else if (char === '"') {
      quoted = true;
    } else if (char === delimiter) {
      row.push(cell);
      cell = "";
    } else if (char === "\n" || char === "\r") {
      if (char === "\r" && clean[i + 1] === "\n") i += 1;
      row.push(cell);
      rows.push(row);
      row = [];
      cell = "";
    } else {
      cell += char;
    }
  }
  if (cell !== "" || row.length > 0) {
    row.push(cell);
    rows.push(row);
  }
  return rows.filter((r) => r.some((value) => value.trim() !== ""));
}

function findColumns(header: string[]): Partial<Record<Column, number>> {
  const normalised = header.map((h) => h.trim().toLowerCase().replace(/ /g, "_"));
  const columns: Partial<Record<Column, number>> = {};
  for (const column of REQUIRED_COLUMNS) {
    const index = normalised.indexOf(column);
    if (index >= 0) columns[column] = index;
  }
  return columns;
}

type ParsedRow = { rowNumber: number } & Record<Column, string>;

/** Header check and row extraction. File-level problems are 400 errors, as on the server. */
export function parseRows(matrix: Matrix): ParsedRow[] {
  if (matrix.length === 0) throw new ValidationError({}, "The first sheet is empty");
  const columns = findColumns(matrix[0]);
  const missing = REQUIRED_COLUMNS.filter((column) => columns[column] === undefined);
  if (missing.length > 0) throw new ValidationError({}, `Missing required column(s): ${missing.join(", ")}`);

  const cell = (values: string[], column: Column) => (values[columns[column]!] ?? "").trim();
  const rows = matrix.slice(1).map((values, index): ParsedRow => ({
    rowNumber: index + 2,
    student_number: cell(values, "student_number"),
    full_name: cell(values, "full_name"),
    email: cell(values, "email"),
    username: cell(values, "username"),
  }));
  if (rows.length === 0) throw new ValidationError({}, "The file contains no student rows");
  return rows;
}

function rowProblems(row: ParsedRow): string[] {
  const problems: string[] = [];
  if (!row.student_number) problems.push("student_number is required");
  else if (!isValidStudentNumber(row.student_number)) problems.push("student_number must be at most 32 letters or digits");
  if (!row.full_name) problems.push("full_name is required");
  else if (row.full_name.length > 200) problems.push("full_name must be at most 200 characters");
  if (!row.email) problems.push("email is required");
  else if (!isValidEmail(row.email)) problems.push("email is not a valid address");
  if (!row.username) problems.push("username is required");
  else if (!isValidUsername(row.username)) problems.push("username must be 3 to 64 characters: letters, digits, '.', '_' or '-'");
  return problems;
}

export type ImportPlan = {
  report: ImportReport;
  /** Rows that need a new account (only filled when the plan has no errors). */
  toCreate: ParsedRow[];
  /** Existing students named by the file: they are enrolled, not created. */
  toEnrol: Student[];
};

/**
 * Plans an import the way the server does: all-or-nothing, rows that already exist are skipped (and enrolled),
 * and passwords are generated only for accounts really created.
 */
export function planImport(matrix: Matrix, existing: Student[], dryRun: boolean, generatePassword: () => string): ImportPlan {
  const rows = parseRows(matrix);
  const byNumber = new Map(existing.map((s) => [s.studentNumber, s]));
  const byUsername = new Map(existing.map((s) => [s.username, s]));
  const numberSeenAt = new Map<string, number>();
  const usernameSeenAt = new Map<string, number>();

  type Planned = { row: ParsedRow; status: ImportRowResult["status"]; message: string | null; match?: Student };
  const planned: Planned[] = rows.map((row) => {
    const problems = rowProblems(row);
    if (problems.length > 0) return { row, status: "ERROR", message: problems.join("; ") };

    const numberRow = numberSeenAt.get(row.student_number);
    if (numberRow !== undefined) return { row, status: "ERROR", message: `Duplicate student_number (first used in row ${numberRow})` };
    numberSeenAt.set(row.student_number, row.rowNumber);
    const usernameRow = usernameSeenAt.get(row.username);
    if (usernameRow !== undefined) return { row, status: "ERROR", message: `Duplicate username (first used in row ${usernameRow})` };
    usernameSeenAt.set(row.username, row.rowNumber);

    const match = byNumber.get(row.student_number);
    if (match) {
      const account = match.username === row.username ? "Student already exists" : `Student already exists with username '${match.username}'`;
      return { row, status: "SKIPPED_EXISTING", message: `${account}; added to this edition`, match };
    }
    if (byUsername.has(row.username)) return { row, status: "ERROR", message: `Username '${row.username}' is already used by another account` };
    return { row, status: "CREATED", message: null };
  });

  const hasErrors = planned.some((p) => p.status === "ERROR");
  const results: ImportRowResult[] = planned.map((p) => ({
    rowNumber: p.row.rowNumber,
    studentNumber: p.row.student_number,
    username: p.row.username,
    status: p.status,
    message: p.message,
    initialPassword: !dryRun && !hasErrors && p.status === "CREATED" ? generatePassword() : null,
  }));

  const count = (status: ImportRowResult["status"]) => results.filter((r) => r.status === status).length;
  const report: ImportReport = {
    dryRun,
    committed: !dryRun && !hasErrors,
    totalRows: results.length,
    created: count("CREATED"),
    skippedExisting: count("SKIPPED_EXISTING"),
    errors: count("ERROR"),
    rows: results,
  };
  return {
    report,
    toCreate: hasErrors ? [] : planned.filter((p) => p.status === "CREATED").map((p) => p.row),
    toEnrol: hasErrors ? [] : planned.flatMap((p) => (p.match ? [p.match] : [])),
  };
}

/** Reads a browser File (.csv or .xlsx) into rows. */
export async function readMatrix(file: File, readXlsx: XlsxReader): Promise<Matrix> {
  const name = file.name.toLowerCase();
  if (name.endsWith(".csv")) return parseCsv(await file.text());
  if (name.endsWith(".xlsx")) {
    try {
      return await readXlsx(file);
    } catch {
      throw new ValidationError({}, "The file is not a valid .xlsx workbook");
    }
  }
  throw new ValidationError({}, "Use an .xlsx or .csv file");
}

/** Default reader: read-excel-file in the browser. Cells become strings. */
export const browserXlsxReader: XlsxReader = async (file) => {
  const { readSheet } = await import("read-excel-file/browser");
  const data = await readSheet(file);
  return data.map((row) => row.map((value) => (value === null || value === undefined ? "" : String(value))));
};

/** CSV of the one-time passwords of a committed import, for "download now". */
export function passwordsCsv(report: ImportReport): string {
  const escape = (value: string) => (/[",\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value);
  const lines = report.rows
    .filter((row) => row.initialPassword)
    .map((row) => [row.studentNumber, row.username, row.initialPassword!].map(escape).join(","));
  return ["student_number,username,initial_password", ...lines].join("\n") + "\n";
}
