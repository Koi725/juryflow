// @vitest-environment node
import { describe, expect, it } from "vitest";
import { readSheet } from "read-excel-file/node";
import writeXlsxFile from "write-excel-file/node";
import { planImport, type Matrix } from "@/services/student/student-import";

/** Builds a real .xlsx workbook and reads it back the way the import does. */
async function roundTrip(rows: (string | number)[][]): Promise<Matrix> {
  const data = rows.map((row) => row.map((value) => ({ value })));
  const buffer = await writeXlsxFile(data).toBuffer();
  const sheet = await readSheet(buffer);
  return sheet.map((row) => row.map((cell) => (cell === null || cell === undefined ? "" : String(cell))));
}

describe("xlsx import", () => {
  it("reads a real workbook into a planned report", async () => {
    const matrix = await roundTrip([
      ["student_number", "full_name", "email", "username"],
      ["A000301", "Student A", "a@students.example", "student.a"],
      ["A000302", "Student B", "not-an-email", "student.b"],
    ]);

    const { report } = planImport(matrix, [], true, () => "x");

    expect(report).toMatchObject({ totalRows: 2, created: 1, errors: 1 });
    expect(report.rows[1].message).toBe("email is not a valid address");
  });
});
