import type { MockUserStore } from "@/services/common/mock-user-store";
import { NotFoundError } from "@/services/common/service-errors";
import type { UserService } from "@/services/user/user-service";
import type { UserResponse } from "@/types/user/user-types";

export class MockUserService implements UserService {
  constructor(private readonly users: MockUserStore) {}

  async listProfessors(): Promise<UserResponse[]> {
    return this.users
      .byRole("PROFESSOR")
      .filter((user) => user.active)
      .map((user) => this.users.toResponse(user));
  }

  async getUser(id: number): Promise<UserResponse> {
    const user = this.users.find(id);
    if (!user) throw new NotFoundError("User not found");
    return this.users.toResponse(user);
  }
}
