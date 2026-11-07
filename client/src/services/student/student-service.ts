import type { Actor } from "@/types/common/common-types";
import type { ImportPreview, ImportResult, RegisterStudentInput, Student } from "@/types/student/student-types";

export interface StudentService {
  listStudents(query?: string): Promise<Student[]>;
  register(actor: Actor, input: RegisterStudentInput): Promise<Student>;
  /** Parses an .xlsx / .csv file and validates every row. Nothing is saved. */
  previewImport(actor: Actor, file: File): Promise<ImportPreview>;
  /** Saves the valid rows of a preview. */
  commitImport(actor: Actor, preview: ImportPreview): Promise<ImportResult>;
}
