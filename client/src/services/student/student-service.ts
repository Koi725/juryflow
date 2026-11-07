import type { Actor, Page } from "@/types/common/common-types";
import type {
  EnrolmentResult,
  ImportReport,
  RegisterStudentInput,
  Student,
  StudentCapabilities,
  StudentQuery,
} from "@/types/student/student-types";

/** Mirrors /api/users (students), /api/editions/{id}/students and the Excel import. All of it is admin-only. */
export interface StudentService {
  readonly capabilities: StudentCapabilities;

  listStudents(query?: StudentQuery): Promise<Page<Student>>;
  register(actor: Actor, input: RegisterStudentInput): Promise<Student>;
  /** Deactivate (false) or reactivate (true) an account. */
  setActive(actor: Actor, studentId: number, active: boolean): Promise<Student>;

  /** Validates the file and reports every row. Nothing is saved. */
  previewImport(actor: Actor, editionId: number, file: File): Promise<ImportReport>;
  /** Imports for real. All-or-nothing: with any error row nothing is written. Passwords are in the report, once. */
  commitImport(actor: Actor, editionId: number, file: File): Promise<ImportReport>;

  listEnrolled(actor: Actor, editionId: number): Promise<Student[]>;
  enrol(actor: Actor, editionId: number, studentIds: number[]): Promise<EnrolmentResult>;
  unenrol(actor: Actor, editionId: number, studentId: number): Promise<void>;
}
