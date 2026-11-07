import { requireAdmin } from "@/services/common/access";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { NotFoundError, ValidationError } from "@/services/common/service-errors";
import { browserXlsxReader, planImport, readMatrix, type XlsxReader } from "@/services/student/student-import";
import type { StudentService } from "@/services/student/student-service";
import { validateRegistration } from "@/services/student/student-validation";
import type { Actor, Page } from "@/types/common/common-types";
import type { UserRecord } from "@/types/user/user-types";
import type {
  EnrolmentResult,
  ImportReport,
  RegisterStudentInput,
  Student,
  StudentCapabilities,
  StudentQuery,
} from "@/types/student/student-types";

const MAX_PAGE_SIZE = 100;
const PASSWORD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

function generatePassword(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  return Array.from(bytes, (byte) => PASSWORD_ALPHABET[byte % PASSWORD_ALPHABET.length]).join("");
}

export class MockStudentService implements StudentService {
  readonly capabilities: StudentCapabilities = { importAccept: ".xlsx,.csv" };

  private readonly enrolments: Map<number, Set<number>>;

  constructor(
    private readonly users: MockUserStore,
    enrolmentSeed: Record<number, number[]> = {},
    private readonly readXlsx: XlsxReader = browserXlsxReader,
  ) {
    this.enrolments = new Map(Object.entries(enrolmentSeed).map(([edition, ids]) => [Number(edition), new Set(ids)]));
  }

  /** True when anybody is enrolled in the edition (used to refuse deleting it). */
  hasEnrolments(editionId: number): boolean {
    return (this.enrolments.get(editionId)?.size ?? 0) > 0;
  }

  async listStudents(query: StudentQuery = {}): Promise<Page<Student>> {
    const term = (query.q ?? "").trim().toLowerCase();
    const page = Math.max(0, query.page ?? 0);
    const size = Math.min(MAX_PAGE_SIZE, Math.max(1, query.size ?? 20));

    const matching = this.currentStudents()
      .filter((s) => query.active === undefined || s.active === query.active)
      .filter(
        (s) =>
          !term ||
          s.fullName.toLowerCase().includes(term) ||
          s.studentNumber.toLowerCase().includes(term) ||
          s.email.toLowerCase().includes(term) ||
          s.username.toLowerCase().includes(term),
      )
      .sort((a, b) => a.fullName.localeCompare(b.fullName) || a.id - b.id);

    return {
      items: matching.slice(page * size, page * size + size),
      page,
      size,
      totalElements: matching.length,
      totalPages: Math.ceil(matching.length / size),
    };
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
        mustChangePassword: true,
      }),
    );
  }

  async setActive(actor: Actor, studentId: number, active: boolean): Promise<Student> {
    requireAdmin(actor);
    const user = this.users.find(studentId);
    if (!user || user.role !== "STUDENT") throw new NotFoundError("User not found");
    return this.toStudent(this.users.setActive(studentId, active)!);
  }

  async previewImport(actor: Actor, editionId: number, file: File): Promise<ImportReport> {
    requireAdmin(actor);
    return (await this.plan(editionId, file, true)).report;
  }

  async commitImport(actor: Actor, editionId: number, file: File): Promise<ImportReport> {
    requireAdmin(actor);
    const plan = await this.plan(editionId, file, false);
    if (plan.report.committed) {
      const enrolled = this.enrolmentsOf(editionId);
      const passwords = new Map(plan.report.rows.map((row) => [row.username, row.initialPassword]));
      for (const row of plan.toCreate) {
        const created = this.users.add({
          username: row.username,
          password: passwords.get(row.username) ?? generatePassword(),
          fullName: row.full_name,
          email: row.email,
          role: "STUDENT",
          admin: false,
          active: true,
          studentNumber: row.student_number,
          mustChangePassword: true,
        });
        enrolled.add(created.id);
      }
      plan.toEnrol.forEach((student) => enrolled.add(student.id));
    }
    return plan.report;
  }

  async listEnrolled(actor: Actor, editionId: number): Promise<Student[]> {
    requireAdmin(actor);
    const ids = this.enrolmentsOf(editionId);
    return this.currentStudents()
      .filter((s) => ids.has(s.id))
      .sort((a, b) => a.fullName.localeCompare(b.fullName) || a.id - b.id);
  }

  async enrol(actor: Actor, editionId: number, studentIds: number[]): Promise<EnrolmentResult> {
    requireAdmin(actor);
    const enrolled = this.enrolmentsOf(editionId);
    const result: EnrolmentResult = { enrolled: [], alreadyEnrolled: [] };
    for (const id of new Set(studentIds)) {
      const user = this.users.find(id);
      if (!user) throw new NotFoundError(`User ${id} not found`);
      if (user.role !== "STUDENT") throw new ValidationError({}, `User ${id} is not a student`);
      if (enrolled.has(id)) result.alreadyEnrolled.push(id);
      else {
        enrolled.add(id);
        result.enrolled.push(id);
      }
    }
    return result;
  }

  async unenrol(actor: Actor, editionId: number, studentId: number): Promise<void> {
    requireAdmin(actor);
    if (!this.enrolmentsOf(editionId).delete(studentId)) throw new NotFoundError("Student is not enrolled in this edition");
  }

  private async plan(editionId: number, file: File, dryRun: boolean) {
    this.enrolmentsOf(editionId);
    return planImport(await readMatrix(file, this.readXlsx), this.currentStudents(), dryRun, generatePassword);
  }

  private enrolmentsOf(editionId: number): Set<number> {
    let ids = this.enrolments.get(editionId);
    if (!ids) {
      ids = new Set();
      this.enrolments.set(editionId, ids);
    }
    return ids;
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
