import { describe, expect, it } from "vitest";
import { ForbiddenError, NotFoundError } from "@/services/common/service-errors";
import { HttpStudentService } from "@/services/student/http-student-service";
import { dto, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";
import type { ImportReport } from "@/types/student/student-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const error = (status: number, message: string) => ({ status, body: { status, message, fieldErrors: [] } });

const report: ImportReport = {
  dryRun: false,
  committed: true,
  totalRows: 2,
  created: 1,
  skippedExisting: 1,
  errors: 0,
  rows: [
    { rowNumber: 2, studentNumber: "A200", username: "student.a", status: "CREATED", message: null, initialPassword: "kX9mPq3TnRw7" },
    { rowNumber: 3, studentNumber: "000001", username: "ana", status: "SKIPPED_EXISTING", message: "Student already exists; already in this edition", initialPassword: null },
  ],
};

describe("HttpStudentService", () => {
  it("reads .xlsx only", () => {
    expect(new HttpStudentService(fakeApi({}).client).capabilities.importAccept).toBe(".xlsx");
  });

  it("lists students with filters as query parameters and maps the page", async () => {
    const api = fakeApi({
      "GET /api/users": () => ({ body: { items: [dto.ana, dto.bruno], page: 1, size: 2, totalElements: 5, totalPages: 3 } }),
    });

    const page = await new HttpStudentService(api.client).listStudents({ q: " ana ", active: true, page: 1, size: 2 });

    expect(Object.fromEntries(api.last().query)).toEqual({ role: "STUDENT", active: "true", q: "ana", page: "1", size: "2" });
    expect(page).toMatchObject({ page: 1, size: 2, totalElements: 5, totalPages: 3 });
    expect(page.items[0]).toEqual({ id: 11, studentNumber: "000001", username: "ana", fullName: "Ana Silva", email: "ana@students.example", active: true });
    expect(page.items[1].active).toBe(false);
  });

  it("omits the filters that are not set", async () => {
    const api = fakeApi({ "GET /api/users": () => ({ body: { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 } }) });

    await new HttpStudentService(api.client).listStudents();

    expect(Object.fromEntries(api.last().query)).toEqual({ role: "STUDENT", page: "0", size: "20" });
  });

  it("registers a student with the DTO fields", async () => {
    const api = fakeApi({ "POST /api/users/students": () => ({ status: 201, body: dto.ana }) });

    const student = await new HttpStudentService(api.client).register(admin, {
      studentNumber: " 000001 ",
      fullName: " Ana Silva ",
      email: " ana@students.example ",
      username: " ana ",
      password: "long-enough-1",
    });

    expect(api.last().json).toEqual({ username: "ana", password: "long-enough-1", fullName: "Ana Silva", email: "ana@students.example", studentNumber: "000001" });
    expect(student.studentNumber).toBe("000001");
  });

  it("deactivates and reactivates through the right endpoints", async () => {
    const api = fakeApi({
      "POST /api/users/12/deactivate": () => ({ body: dto.bruno }),
      "POST /api/users/12/reactivate": () => ({ body: { ...dto.bruno, active: true } }),
    });
    const service = new HttpStudentService(api.client);

    expect((await service.setActive(admin, 12, false)).active).toBe(false);
    expect((await service.setActive(admin, 12, true)).active).toBe(true);
    expect(api.calls.map((c) => c.path)).toEqual(["/api/users/12/deactivate", "/api/users/12/reactivate"]);
  });

  it("uploads the file as multipart part 'file' with dryRun=true for a check", async () => {
    const api = fakeApi({ "POST /api/editions/2/students/import": () => ({ body: { ...report, dryRun: true, committed: false } }) }, { token: "t" });
    const file = new File(["bytes"], "students.xlsx");

    const result = await new HttpStudentService(api.client).previewImport(admin, 2, file);

    const call = api.last();
    expect(call.query.get("dryRun")).toBe("true");
    expect(call.form?.get("file")).toBeInstanceOf(File);
    expect((call.form?.get("file") as File).name).toBe("students.xlsx");
    expect(call.headers["Content-Type"]).toBeUndefined();
    expect(call.headers.Authorization).toBe("Bearer t");
    expect(result.dryRun).toBe(true);
  });

  it("commits with dryRun=false and returns the one-time passwords of the report", async () => {
    const api = fakeApi({ "POST /api/editions/2/students/import": () => ({ body: report }) });

    const result = await new HttpStudentService(api.client).commitImport(admin, 2, new File(["bytes"], "students.xlsx"));

    expect(api.last().query.get("dryRun")).toBe("false");
    expect(result).toEqual(report);
    expect(result.rows[0].initialPassword).toBe("kX9mPq3TnRw7");
  });

  it("shows the server's message for a bad file", async () => {
    const api = fakeApi({ "POST /api/editions/2/students/import": () => error(400, "Missing required column(s): username") });

    await expect(new HttpStudentService(api.client).previewImport(admin, 2, new File(["x"], "s.xlsx"))).rejects.toThrow("Missing required column(s): username");
  });

  it("lists, enrols and removes the students of an edition", async () => {
    const api = fakeApi({
      "GET /api/editions/2/students": () => ({ body: [dto.ana] }),
      "POST /api/editions/2/students": () => ({ body: { enrolled: [12], alreadyEnrolled: [11] } }),
      "DELETE /api/editions/2/students/11": () => ({ status: 204 }),
    });
    const service = new HttpStudentService(api.client);

    expect((await service.listEnrolled(admin, 2)).map((s) => s.username)).toEqual(["ana"]);
    expect(await service.enrol(admin, 2, [12, 11])).toEqual({ enrolled: [12], alreadyEnrolled: [11] });
    expect(api.calls[1].json).toEqual({ studentIds: [12, 11] });
    await expect(service.unenrol(admin, 2, 11)).resolves.toBeUndefined();
  });

  it("maps 403 and 404", async () => {
    const forbidden = fakeApi({ "GET /api/users": () => error(403, "Access denied") });
    const missing = fakeApi({ "DELETE /api/editions/2/students/99": () => error(404, "Student is not enrolled in this edition") });

    await expect(new HttpStudentService(forbidden.client).listStudents()).rejects.toBeInstanceOf(ForbiddenError);
    await expect(new HttpStudentService(missing.client).unenrol(admin, 2, 99)).rejects.toBeInstanceOf(NotFoundError);
  });
});
