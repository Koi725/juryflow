import type { HttpClient } from "@/services/common/http-client";
import type { UserService } from "@/services/user/user-service";
import type { UserResponse } from "@/types/user/user-types";

/** GET /api/professors answers for every professor; reading any single user is admin-only. */
export class HttpUserService implements UserService {
  constructor(private readonly http: HttpClient) {}

  listProfessors(): Promise<UserResponse[]> {
    return this.http.get<UserResponse[]>("/api/professors");
  }

  getUser(id: number): Promise<UserResponse> {
    return this.http.get<UserResponse>(`/api/users/${id}`);
  }
}
