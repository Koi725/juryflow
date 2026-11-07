// @vitest-environment node
import { describe, expect, it } from "vitest";
import { readSheet } from "read-excel-file/node";
import writeXlsxFile from "write-excel-file/node";
import { buildPreview, type Matrix } from "@/services/student/student-import";

/** Builds a real .xlsx workbook and reads it back the way the import screen does. */
async function roundTrip(rows: (string | number)[][]): Promise<Matrix> {
  const data = rows.map((row) => row.map((value) => ({ value })));
  const buffer = await writeXlsxFile(data).toBuffer();
  const sheet = await readSheet(buffer);
  return sheet.map((row) => row.map((cell) => (cell === null || cell === undefined ? "" : String(cell))));
}

describe("xlsx import", () => {
  it("reads a real workbook into a validated preview", async () => {
    const matrix = await roundTrip([
      ["Number", "Name", "Email", "Username"],
      ["000301", "Student A", "a@students.example", "student.a"],
      ["000302", "Student B", "not-an-email", "student.b"],
    ]);

    const preview = buildPreview("students.xlsx", matrix, []);

    expect(preview.fileError).toBeNull();
    expect(preview.validCount).toBe(1);
    expect(preview.rows[1].errors).toContain("Invalid email");
  });
});
