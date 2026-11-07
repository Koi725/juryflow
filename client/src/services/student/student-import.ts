import type { ImportPreview, ImportRow, Student } from "@/types/student/student-types";
import { isValidEmail, isValidStudentNumber, isValidUsername } from "@/services/student/student-validation";

export type Matrix = string[][];

/** Reads the first sheet of an .xlsx file as rows of strings. Injected so tests do not need a browser worker. */
export type XlsxReader = (file: Blob) => Promise<Matrix>;

type Column = "studentNumber" | "fullName" | "email" | "username";

const HEADER_ALIASES: Record<Column, string[]> = {
  studentNumber: ["number", "student number", "student_number", "studentnumber", "student no", "nr"],
  fullName: ["name", "full name", "fullname", "student name"],
  email: ["email", "e-mail", "mail"],
  username: ["username", "user", "login"],
};

const REQUIRED: Column[] = ["studentNumber", "fullName", "email"];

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
  const normalised = header.map((h) => h.trim().toLowerCase());
  const columns: Partial<Record<Column, number>> = {};
  for (const [column, aliases] of Object.entries(HEADER_ALIASES) as [Column, string[]][]) {
    const index = normalised.findIndex((h) => aliases.includes(h));
    if (index >= 0) columns[column] = index;
  }
  return columns;
}

function usernameFromEmail(email: string): string {
  return email.split("@")[0].toLowerCase().replace(/[^a-z0-9._-]/g, "");
}

/** Turns file rows into a preview with row-by-row errors. Pure, so it is unit tested. */
export function buildPreview(fileName: string, matrix: Matrix, existing: Student[]): ImportPreview {
  const failed = (fileError: string): ImportPreview => ({ fileName, rows: [], validCount: 0, errorCount: 0, fileError });

  if (matrix.length === 0) return failed("The file is empty");

  const columns = findColumns(matrix[0]);
  const missing = REQUIRED.filter((column) => columns[column] === undefined);
  if (missing.length > 0) {
    return failed("Missing columns: " + missing.map((m) => HEADER_ALIASES[m][0]).join(", ") + ". Expected: number, name, email, username");
  }
  if (matrix.length === 1) return failed("The file has a header but no data rows");

  const takenNumbers = new Set(existing.map((s) => s.studentNumber));
  const takenUsernames = new Set(existing.map((s) => s.username));
  const seenNumbers = new Set<string>();
  const seenUsernames = new Set<string>();

  const cell = (row: string[], column: Column) => (columns[column] === undefined ? "" : (row[columns[column]!] ?? "").trim());

  const rows: ImportRow[] = matrix.slice(1).map((values, index) => {
    const email = cell(values, "email");
    const username = cell(values, "username") || usernameFromEmail(email);
    const row: ImportRow = {
      rowNumber: index + 2,
      studentNumber: cell(values, "studentNumber"),
      fullName: cell(values, "fullName"),
      email,
      username,
      errors: [],
    };

    if (!row.studentNumber) row.errors.push("Number is required");
    else if (!isValidStudentNumber(row.studentNumber)) row.errors.push("Number must have 5 to 9 digits");
    else if (takenNumbers.has(row.studentNumber)) row.errors.push("Number already registered");
    else if (seenNumbers.has(row.studentNumber)) row.errors.push("Number repeated in the file");

    if (row.fullName.length < 3) row.errors.push("Name is required");

    if (!row.email) row.errors.push("Email is required");
    else if (!isValidEmail(row.email)) row.errors.push("Invalid email");

    if (row.email && isValidEmail(row.email)) {
      if (!isValidUsername(row.username)) row.errors.push("Cannot derive a valid username");
      else if (takenUsernames.has(row.username)) row.errors.push("Username already taken");
      else if (seenUsernames.has(row.username)) row.errors.push("Username repeated in the file");
    }

    if (row.studentNumber) seenNumbers.add(row.studentNumber);
    if (row.username) seenUsernames.add(row.username);
    return row;
  });

  const errorCount = rows.filter((row) => row.errors.length > 0).length;
  return { fileName, rows, validCount: rows.length - errorCount, errorCount, fileError: null };
}

/** Reads a browser File (.csv or .xlsx) into a preview. */
export async function previewFile(file: File, existing: Student[], readXlsx: XlsxReader): Promise<ImportPreview> {
  const name = file.name.toLowerCase();
  if (name.endsWith(".csv")) return buildPreview(file.name, parseCsv(await file.text()), existing);
  if (name.endsWith(".xlsx")) {
    try {
      return buildPreview(file.name, await readXlsx(file), existing);
    } catch {
      return { fileName: file.name, rows: [], validCount: 0, errorCount: 0, fileError: "The Excel file could not be read" };
    }
  }
  return { fileName: file.name, rows: [], validCount: 0, errorCount: 0, fileError: "Use an .xlsx or .csv file" };
}

/** Default reader: read-excel-file in the browser. Cells become strings. */
export const browserXlsxReader: XlsxReader = async (file) => {
  const { readSheet } = await import("read-excel-file/browser");
  const data = await readSheet(file);
  return data.map((row) => row.map((value) => (value === null || value === undefined ? "" : String(value))));
};
