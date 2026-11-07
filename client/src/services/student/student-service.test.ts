import { beforeEach, describe, expect, it } from "vitest";
import { MockUserStore } from "@/services/common/mock-user-store";
import { ForbiddenError, ValidationError } from "@/services/common/service-errors";
import { buildPreview, parseCsv, previewFile } from "@/services/student/student-import";
import { MockStudentService } from "@/services/student/mock-student-service";
import { validateRegistration } from "@/services/student/student-validation";
import { userSeed } from "@/data/user/user-data";
import type { Actor } from "@/types/common/common-types";
import type { RegisterStudentInput, Student } from "@/types/student/student-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const professor: Actor = { userId: 2, role: "PROFESSOR", admin: false };

const valid: RegisterStudentInput = {
  studentNumber: "000101",
  fullName: "Student New",
  email: "new@students.example",
  username: "student.new",
  password: "long-enough-1",
};

const existing: Student[] = [
  { id: 11, studentNumber: "000001", username: "ana", fullName: "Ana Silva", email: "ana@students.example", active: true },
];

describe("registration validation", () => {
  it("accepts a complete valid student", () => {
    expect(validateRegistration(valid, existing)).toEqual({});
  });

  it("reports every invalid field", () => {
    const errors = validateRegistration(
      { studentNumber: "12", fullName: "A", email: "nope", username: "A B", password: "short" },
      existing,
    );

    expect(Object.keys(errors).sort()).toEqual(["email", "fullName", "password", "studentNumber", "username"]);
  });

  it("rejects duplicate number and username", () => {
    const errors = validateRegistration({ ...valid, studentNumber: "000001", username: "ana" }, existing);

    expect(errors.studentNumber).toMatch(/already/);
    expect(errors.username).toMatch(/taken/);
  });
});

describe("CSV parsing", () => {
  it("parses commas, quotes and CRLF", () => {
    const rows = parseCsv('number,name,email\r\n000101,"Doe, Jane",jane@x.example\r\n');

    expect(rows).toEqual([
      ["number", "name", "email"],
      ["000101", "Doe, Jane", "jane@x.example"],
    ]);
  });

  it("detects semicolons and skips blank lines", () => {
    expect(parseCsv("number;name;email\n\n000101;Jane;jane@x.example")).toEqual([
      ["number", "name", "email"],
      ["000101", "Jane", "jane@x.example"],
    ]);
  });
});

describe("import preview", () => {
  const header = ["Number", "Name", "Email", "Username"];

  it("marks valid rows and reports row-by-row errors", () => {
    const preview = buildPreview(
      "students.csv",
      [
        header,
        ["000101", "Student X", "x@students.example", "student.x"],
        ["000001", "Student Z", "z@students.example", "student.z"],
        ["000104", "Student W", "not-an-email", ""],
        ["", "Student V", "v@students.example", ""],
      ],
      existing,
    );

    expect(preview.fileError).toBeNull();
    expect(preview.validCount).toBe(1);
    expect(preview.errorCount).toBe(3);
    expect(preview.rows[0].errors).toEqual([]);
    expect(preview.rows[1].errors).toContain("Number already registered");
    expect(preview.rows[2].errors).toContain("Invalid email");
    expect(preview.rows[3].errors).toContain("Number is required");
    expect(preview.rows.map((r) => r.rowNumber)).toEqual([2, 3, 4, 5]);
  });

  it("derives the username from the email when it is blank", () => {
    const preview = buildPreview("s.csv", [header, ["000102", "Student Y", "Y.Name@students.example", ""]], existing);

    expect(preview.rows[0].username).toBe("y.name");
    expect(preview.rows[0].errors).toEqual([]);
  });

  it("flags numbers and usernames repeated inside the file", () => {
    const preview = buildPreview(
      "s.csv",
      [header, ["000102", "Student Y", "y@students.example", "same"], ["000102", "Student Q", "q@students.example", "same"]],
      existing,
    );

    expect(preview.rows[1].errors).toEqual(["Number repeated in the file", "Username repeated in the file"]);
  });

  it("rejects files with missing columns, no rows, or no content", () => {
    expect(buildPreview("a.csv", [["name", "email"], ["x", "y"]], existing).fileError).toMatch(/Missing columns: number/);
    expect(buildPreview("a.csv", [header], existing).fileError).toMatch(/no data rows/);
    expect(buildPreview("a.csv", [], existing).fileError).toMatch(/empty/);
  });

  it("reads a .csv File and refuses other file types", async () => {
    const csv = new File(["number,name,email\n000103,Student U,student.u@students.example"], "list.csv", { type: "text/csv" });
    const txt = new File(["x"], "list.txt");
    const reader = async () => [];

    expect((await previewFile(csv, existing, reader)).validCount).toBe(1);
    expect((await previewFile(txt, existing, reader)).fileError).toMatch(/xlsx or .csv/);
  });

  it("reports an unreadable .xlsx instead of throwing", async () => {
    const broken = new File(["not a workbook"], "list.xlsx");

    const preview = await previewFile(broken, existing, async () => {
      throw new Error("bad zip");
    });

    expect(preview.fileError).toMatch(/could not be read/);
  });
});

describe("MockStudentService", () => {
  let service: MockStudentService;
  beforeEach(() => {
    service = new MockStudentService(new MockUserStore(userSeed));
  });

  it("lists and searches students", async () => {
    expect((await service.listStudents()).length).toBe(userSeed.filter((u) => u.role === "STUDENT").length);
    expect((await service.listStudents("ana")).map((s) => s.username)).toContain("ana");
    expect(await service.listStudents("zzz")).toEqual([]);
  });

  it("registers a student for admins only", async () => {
    await expect(service.register(professor, valid)).rejects.toBeInstanceOf(ForbiddenError);

    const created = await service.register(admin, valid);

    expect(created.studentNumber).toBe("000101");
    expect((await service.listStudents("000101")).length).toBe(1);
  });

  it("refuses an invalid registration", async () => {
    await expect(service.register(admin, { ...valid, email: "bad" })).rejects.toBeInstanceOf(ValidationError);
  });

  it("imports only the valid rows of a preview", async () => {
    const file = new File(["number,name,email\n000201,Student A,student.a@s.example\n000001,Dup,dup.student@s.example"], "x.csv");
    const preview = await service.previewImport(admin, file);

    const result = await service.commitImport(admin, preview);

    expect(result).toEqual({ imported: 1, skipped: 1 });
    expect((await service.listStudents("000201")).length).toBe(1);
  });
});
