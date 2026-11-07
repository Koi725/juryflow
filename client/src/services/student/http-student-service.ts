import type { HttpClient } from "@/services/common/http-client";
import type { StudentService } from "@/services/student/student-service";
import type { Actor, Page } from "@/types/common/common-types";
import type { UserResponse } from "@/types/user/user-types";
import type {
  EnrolmentResult,
  ImportReport,
  RegisterStudentInput,
  Student,
  StudentCapabilities,
  StudentQuery,
} from "@/types/student/student-types";

function toStudent(user: UserResponse): Student {
  return {
    id: user.id,
    studentNumber: user.studentNumber ?? "",
    username: user.username,
    fullName: user.fullName,
    email: user.email,
    active: user.active,
  };
}

/** Student accounts, edition enrolment and the Excel import from the Spring Boot API. All of it is admin-only. */
export class HttpStudentService implements StudentService {
  /** The server reads .xlsx only. */
  readonly capabilities: StudentCapabilities = { importAccept: ".xlsx" };

  constructor(private readonly http: HttpClient) {}

  async listStudents(query: StudentQuery = {}): Promise<Page<Student>> {
    const page = await this.http.get<Page<UserResponse>>("/api/users", {
      role: "STUDENT",
      active: query.active,
      q: query.q?.trim(),
      page: query.page ?? 0,
      size: query.size ?? 20,
    });
    return { ...page, items: page.items.map(toStudent) };
  }

  async register(_actor: Actor, input: RegisterStudentInput): Promise<Student> {
    const user = await this.http.post<UserResponse>("/api/users/students", {
      json: {
        username: input.username.trim(),
        password: input.password,
        fullName: input.fullName.trim(),
        email: input.email.trim(),
        studentNumber: input.studentNumber.trim(),
      },
    });
    return toStudent(user);
  }

  async setActive(_actor: Actor, studentId: number, active: boolean): Promise<Student> {
    return toStudent(await this.http.post<UserResponse>(`/api/users/${studentId}/${active ? "reactivate" : "deactivate"}`));
  }

  previewImport(_actor: Actor, editionId: number, file: File): Promise<ImportReport> {
    return this.upload(editionId, file, true);
  }

  commitImport(_actor: Actor, editionId: number, file: File): Promise<ImportReport> {
    return this.upload(editionId, file, false);
  }

  async listEnrolled(_actor: Actor, editionId: number): Promise<Student[]> {
    return (await this.http.get<UserResponse[]>(`/api/editions/${editionId}/students`)).map(toStudent);
  }

  enrol(_actor: Actor, editionId: number, studentIds: number[]): Promise<EnrolmentResult> {
    return this.http.post<EnrolmentResult>(`/api/editions/${editionId}/students`, { json: { studentIds } });
  }

  async unenrol(_actor: Actor, editionId: number, studentId: number): Promise<void> {
    await this.http.delete(`/api/editions/${editionId}/students/${studentId}`);
  }

  private upload(editionId: number, file: File, dryRun: boolean): Promise<ImportReport> {
    const form = new FormData();
    form.append("file", file, file.name);
    return this.http.post<ImportReport>(`/api/editions/${editionId}/students/import`, { form, query: { dryRun } });
  }
}
