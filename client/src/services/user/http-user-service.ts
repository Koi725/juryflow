import type { HttpClient } from "@/services/common/http-client";
import { withFieldNames } from "@/services/common/field-names";
import type { UserService } from "@/services/user/user-service";
import type { Actor, Page } from "@/types/common/common-types";
import type { NewProfessorInput, UserResponse } from "@/types/user/user-types";

/** GET /api/professors answers for every professor; reading or changing accounts is admin-only. */
export class HttpUserService implements UserService {
  constructor(private readonly http: HttpClient) {}

  listProfessors(): Promise<UserResponse[]> {
    return this.http.get<UserResponse[]>("/api/professors");
  }

  getUser(id: number): Promise<UserResponse> {
    return this.http.get<UserResponse>(`/api/users/${id}`);
  }

  listAllProfessors(page: number, size: number): Promise<Page<UserResponse>> {
    return this.http.get<Page<UserResponse>>("/api/users", { role: "PROFESSOR", page, size });
  }

  createProfessor(_actor: Actor, input: NewProfessorInput): Promise<UserResponse> {
    return withFieldNames({}, () =>
      this.http.post<UserResponse>("/api/users/professors", {
        json: { username: input.username.trim(), password: input.password, fullName: input.fullName.trim(), email: input.email.trim(), admin: input.admin },
      }),
    );
  }

  setAdmin(_actor: Actor, userId: number, admin: boolean): Promise<UserResponse> {
    return this.http.put<UserResponse>(`/api/users/${userId}/admin`, { json: { admin } });
  }
}
