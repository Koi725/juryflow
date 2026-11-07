import { beforeEach, describe, expect, it } from "vitest";
import { MockUserStore } from "@/services/common/mock-user-store";
import { ForbiddenError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import { parseCsv, passwordsCsv, planImport, readMatrix } from "@/services/student/student-import";
import { MockStudentService } from "@/services/student/mock-student-service";
import { validateRegistration } from "@/services/student/student-validation";
import { userSeed } from "@/data/user/user-data";
import type { Actor } from "@/types/common/common-types";
import type { RegisterStudentInput, Student } from "@/types/student/student-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const professor: Actor = { userId: 2, role: "PROFESSOR", admin: false };

const valid: RegisterStudentInput = {
  studentNumber: "A000101",
  fullName: "Student New",
  email: "new@students.example",
  username: "student.new",
  password: "long-enough-1",
};

const existing: Student[] = [
  { id: 11, studentNumber: "000001", username: "ana", fullName: "Ana Silva", email: "ana@students.example", active: true },
];

describe("registration validation (same rules as the server)", () => {
  it("accepts a complete valid student, with letters in the number", () => {
    expect(validateRegistration(valid, existing)).toEqual({});
  });

  it("reports every invalid field", () => {
    const errors = validateRegistration({ studentNumber: "12 34", fullName: " ", email: "nope", username: "A B", password: "short" }, existing);

    expect(Object.keys(errors).sort()).toEqual(["email", "fullName", "password", "studentNumber", "username"]);
  });

  it("rejects duplicate number and username, and a password over the BCrypt limit", () => {
    const errors = validateRegistration({ ...valid, studentNumber: "000001", username: "ana", password: "x".repeat(73) }, existing);

    expect(errors.studentNumber).toMatch(/already/);
    expect(errors.username).toMatch(/taken/);
    expect(errors.password).toMatch(/72/);
  });
});

describe("CSV parsing", () => {
  it("parses commas, quotes and CRLF", () => {
    expect(parseCsv('student_number,full_name\r\n000101,"Doe, Jane"\r\n')).toEqual([
      ["student_number", "full_name"],
      ["000101", "Doe, Jane"],
    ]);
  });

  it("detects semicolons and skips blank lines", () => {
    expect(parseCsv("a;b\n\n1;2")).toEqual([["a", "b"], ["1", "2"]]);
  });
});

describe("import planning (mirrors the server importer)", () => {
  const header = ["student_number", "full_name", "email", "username"];
  const password = () => "Pw-generated";

  it("reports new accounts, existing students and row errors in a dry run, without passwords", () => {
    const plan = planImport(
      [
        header,
        ["000101", "Student X", "x@students.example", "student.x"],
        ["000001", "Ana Silva", "ana@students.example", "ana"],
        ["000104", "Student W", "not-an-email", "student.w"],
      ],
      existing,
      true,
      password,
    );

    const { report } = plan;
    expect(report).toMatchObject({ dryRun: true, committed: false, totalRows: 3, created: 1, skippedExisting: 1, errors: 1 });
    expect(report.rows.map((r) => r.status)).toEqual(["CREATED", "SKIPPED_EXISTING", "ERROR"]);
    expect(report.rows.map((r) => r.rowNumber)).toEqual([2, 3, 4]);
    expect(report.rows[1].message).toBe("Student already exists; added to this edition");
    expect(report.rows[2].message).toBe("email is not a valid address");
    expect(report.rows.every((r) => r.initialPassword === null)).toBe(true);
  });

  it("generates a password only for accounts created in a real run without errors", () => {
    const { report, toCreate, toEnrol } = planImport(
      [header, ["000101", "Student X", "x@students.example", "student.x"], ["000001", "Ana Silva", "ana@students.example", "ana"]],
      existing,
      false,
      password,
    );

    expect(report.committed).toBe(true);
    expect(report.rows.map((r) => r.initialPassword)).toEqual(["Pw-generated", null]);
    expect(toCreate.map((r) => r.student_number)).toEqual(["000101"]);
    expect(toEnrol.map((s) => s.id)).toEqual([11]);
  });

  it("is all-or-nothing: any error row means nothing is created and no passwords are issued", () => {
    const plan = planImport(
      [header, ["000101", "Student X", "x@students.example", "student.x"], ["", "Student V", "v@students.example", "student.v"]],
      existing,
      false,
      password,
    );

    expect(plan.report.committed).toBe(false);
    expect(plan.report.rows.every((r) => r.initialPassword === null)).toBe(true);
    expect(plan.toCreate).toEqual([]);
    expect(plan.toEnrol).toEqual([]);
  });

  it("lists every problem of a row, like the server", () => {
    const [row] = planImport([header, ["", "", "bad", "x"]], existing, true, password).report.rows;

    expect(row.message).toBe("student_number is required; full_name is required; email is not a valid address; username must be 3 to 64 characters: letters, digits, '.', '_' or '-'");
  });

  it("flags duplicates inside the file and usernames used by other accounts", () => {
    const { report } = planImport(
      [
        header,
        ["000101", "Student X", "x@students.example", "student.x"],
        ["000101", "Student Y", "y@students.example", "student.y"],
        ["000102", "Student Z", "z@students.example", "student.x"],
        ["000103", "Student Q", "q@students.example", "ana"],
      ],
      existing,
      true,
      password,
    );

    expect(report.rows[1].message).toBe("Duplicate student_number (first used in row 2)");
    expect(report.rows[2].message).toBe("Duplicate username (first used in row 2)");
    expect(report.rows[3].message).toBe("Username 'ana' is already used by another account");
  });

  it("rejects an unusable file with a 400 and the server's messages", () => {
    expect(() => planImport([["name", "email"], ["a", "b"]], existing, true, password)).toThrow("Missing required column(s): student_number, full_name, username");
    expect(() => planImport([header], existing, true, password)).toThrow("The file contains no student rows");
    expect(() => planImport([], existing, true, password)).toThrow("The first sheet is empty");
  });

  it("accepts header names with spaces and capitals, like the server", () => {
    const { report } = planImport([["Student Number", "Full Name", "Email", "Username"], ["000101", "Student X", "x@students.example", "student.x"]], existing, true, password);

    expect(report.created).toBe(1);
  });

  it("builds a CSV of the issued passwords", () => {
    const { report } = planImport([header, ["000101", "Student X", "x@students.example", "student.x"]], existing, false, password);

    expect(passwordsCsv(report)).toBe("student_number,username,initial_password\n000101,student.x,Pw-generated\n");
  });

  it("reads a .csv File and refuses other file types", async () => {
    const csv = new File(["student_number,full_name\n1,A"], "list.csv");

    expect(await readMatrix(csv, async () => [])).toEqual([["student_number", "full_name"], ["1", "A"]]);
    await expect(readMatrix(new File(["x"], "list.txt"), async () => [])).rejects.toThrow(/xlsx or .csv/);
  });

  it("reports an unreadable .xlsx instead of crashing", async () => {
    await expect(
      readMatrix(new File(["not a workbook"], "list.xlsx"), async () => {
        throw new Error("bad zip");
      }),
    ).rejects.toThrow("The file is not a valid .xlsx workbook");
  });
});

describe("MockStudentService", () => {
  let service: MockStudentService;
  const csv = (rows: string[]) => new File([["student_number,full_name,email,username", ...rows].join("\n")], "students.csv");
  const studentCount = userSeed.filter((u) => u.role === "STUDENT").length;

  beforeEach(() => {
    service = new MockStudentService(new MockUserStore(userSeed), { 2: [11, 12] });
  });

  it("lists, searches, filters and pages students", async () => {
    const all = await service.listStudents();
    expect(all.totalElements).toBe(studentCount);
    expect(all.items).toHaveLength(18);
    expect(all.items[0].fullName).toBe("Ana Silva");

    expect((await service.listStudents({ q: "paulo" })).items.map((s) => s.username)).toEqual(["paulo"]);
    expect((await service.listStudents({ q: "zzz" })).items).toEqual([]);

    const second = await service.listStudents({ size: 10, page: 1 });
    expect(second).toMatchObject({ page: 1, size: 10, totalPages: 2 });
    expect(second.items).toHaveLength(8);
  });

  it("registers a student for admins only and validates", async () => {
    await expect(service.register(professor, valid)).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.register(admin, { ...valid, email: "bad" })).rejects.toBeInstanceOf(ValidationError);

    const created = await service.register(admin, valid);

    expect(created.studentNumber).toBe("A000101");
    expect((await service.listStudents({ q: "A000101" })).totalElements).toBe(1);
  });

  it("deactivates and reactivates an account, and filters by status", async () => {
    expect((await service.setActive(admin, 11, false)).active).toBe(false);
    expect((await service.listStudents({ active: false })).items.map((s) => s.id)).toEqual([11]);
    expect((await service.setActive(admin, 11, true)).active).toBe(true);
    await expect(service.setActive(admin, 1, false)).rejects.toBeInstanceOf(NotFoundError);
    await expect(service.setActive(professor, 11, false)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("a dry run reports but never writes", async () => {
    const report = await service.previewImport(admin, 2, csv(["A200,Student A,a1@students.example,student.a1"]));

    expect(report).toMatchObject({ dryRun: true, committed: false, created: 1 });
    expect((await service.listStudents({ q: "A200" })).totalElements).toBe(0);
  });

  it("a committed import creates accounts, enrols them and returns the one-time passwords", async () => {
    const report = await service.commitImport(admin, 2, csv(["A200,Student A,a1@students.example,student.a1", "000003,Carla Dias,carla@students.example,carla"]));

    expect(report).toMatchObject({ dryRun: false, committed: true, created: 1, skippedExisting: 1 });
    expect(report.rows[0].initialPassword).toMatch(/^[A-Za-z0-9]{12}$/);
    expect(report.rows[1].initialPassword).toBeNull();
    const enrolled = (await service.listEnrolled(admin, 2)).map((s) => s.studentNumber);
    expect(enrolled).toEqual(expect.arrayContaining(["A200", "000003", "000001", "000002"]));
  });

  it("an import with an error row writes nothing", async () => {
    const report = await service.commitImport(admin, 2, csv(["A200,Student A,a1@students.example,student.a1", "A201,Student B,not-an-email,student.b"]));

    expect(report.committed).toBe(false);
    expect(report.rows.every((r) => r.initialPassword === null)).toBe(true);
    expect((await service.listStudents({ q: "A200" })).totalElements).toBe(0);
  });

  it("imports are admin-only and need a usable file", async () => {
    await expect(service.previewImport(professor, 2, csv(["x"]))).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.previewImport(admin, 2, new File(["a,b\n1,2"], "x.csv"))).rejects.toThrow(/Missing required column/);
  });

  it("enrols, reports repeats and removes students from an edition", async () => {
    expect(await service.enrol(admin, 2, [13, 11])).toEqual({ enrolled: [13], alreadyEnrolled: [11] });
    expect((await service.listEnrolled(admin, 2)).map((s) => s.id)).toEqual([11, 12, 13]);

    await service.unenrol(admin, 2, 13);

    expect((await service.listEnrolled(admin, 2)).map((s) => s.id)).toEqual([11, 12]);
    await expect(service.unenrol(admin, 2, 13)).rejects.toBeInstanceOf(NotFoundError);
    await expect(service.enrol(admin, 2, [1])).rejects.toThrow(/not a student/);
    await expect(service.enrol(admin, 2, [999])).rejects.toBeInstanceOf(NotFoundError);
  });

  it("registers a student who must change the password at the first login", async () => {
    const store = new MockUserStore(userSeed);
    const service = new MockStudentService(store, { 2: [] });

    const student = await service.register(admin, valid);

    expect(store.toResponse(store.find(student.id)!).mustChangePassword).toBe(true);
    store.setPassword(student.id, "something-new-1");
    expect(store.toResponse(store.find(student.id)!).mustChangePassword).toBe(false);
  });
});
