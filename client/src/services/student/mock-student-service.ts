import { requireAdmin } from "@/services/common/access";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { ValidationError } from "@/services/common/service-errors";
import { browserXlsxReader, previewFile, type XlsxReader } from "@/services/student/student-import";
import type { StudentService } from "@/services/student/student-service";
import { validateRegistration } from "@/services/student/student-validation";
import type { Actor } from "@/types/common/common-types";
import type { UserRecord } from "@/types/user/user-types";
import type { ImportPreview, ImportResult, RegisterStudentInput, Student } from "@/types/student/student-types";

export class MockStudentService implements StudentService {
  constructor(
    private readonly users: MockUserStore,
    private readonly readXlsx: XlsxReader = browserXlsxReader,
  ) {}

  async listStudents(query = ""): Promise<Student[]> {
    const term = query.trim().toLowerCase();
    return this.currentStudents().filter(
      (s) =>
        !term ||
        s.fullName.toLowerCase().includes(term) ||
        s.studentNumber.includes(term) ||
        s.email.toLowerCase().includes(term) ||
        s.username.includes(term),
    );
  }

  async register(actor: Actor, input: RegisterStudentInput): Promise<Student> {
    requireAdmin(actor);
    const errors = validateRegistration(input, this.currentStudents());
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    return this.toStudent(
      this.users.add({
        username: input.username.trim(),
        password: input.password,
        fullName: input.fullName.trim(),
        email: input.email.trim(),
        role: "STUDENT",
        admin: false,
        active: true,
        studentNumber: input.studentNumber.trim(),
      }),
    );
  }

  async previewImport(actor: Actor, file: File): Promise<ImportPreview> {
    requireAdmin(actor);
    return previewFile(file, this.currentStudents(), this.readXlsx);
  }

  async commitImport(actor: Actor, preview: ImportPreview): Promise<ImportResult> {
    requireAdmin(actor);
    const valid = preview.rows.filter((row) => row.errors.length === 0);
    for (const row of valid) {
      this.users.add({
        username: row.username,
        // Mock only: the real server generates and delivers initial credentials.
        password: crypto.randomUUID(),
        fullName: row.fullName,
        email: row.email,
        role: "STUDENT",
        admin: false,
        active: true,
        studentNumber: row.studentNumber,
      });
    }
    return { imported: valid.length, skipped: preview.rows.length - valid.length };
  }

  private currentStudents(): Student[] {
    return this.users.byRole("STUDENT").map((user) => this.toStudent(user));
  }

  private toStudent(user: UserRecord): Student {
    return {
      id: user.id,
      studentNumber: user.studentNumber ?? "",
      username: user.username,
      fullName: user.fullName,
      email: user.email,
      active: user.active,
    };
  }
}
