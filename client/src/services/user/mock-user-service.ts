import { requireAdmin } from "@/services/common/access";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import type { UserService } from "@/services/user/user-service";
import { validateNewProfessor } from "@/services/user/user-validation";
import type { Actor, Page } from "@/types/common/common-types";
import type { NewProfessorInput, UserResponse } from "@/types/user/user-types";

const MAX_PAGE_SIZE = 100;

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

  async listAllProfessors(page: number, size: number): Promise<Page<UserResponse>> {
    const everyone = this.users.byRole("PROFESSOR").map((user) => this.users.toResponse(user)).sort((a, b) => a.fullName.localeCompare(b.fullName));
    const pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    const totalPages = Math.max(1, Math.ceil(everyone.length / pageSize));
    return { items: everyone.slice(page * pageSize, page * pageSize + pageSize), page, size: pageSize, totalElements: everyone.length, totalPages };
  }

  async createProfessor(actor: Actor, input: NewProfessorInput): Promise<UserResponse> {
    requireAdmin(actor);
    const errors = validateNewProfessor(input, this.users.all().map((user) => this.users.toResponse(user)));
    if (Object.keys(errors).length > 0) {
      if (errors.username === "Username already taken") throw new ConflictError("Username already taken");
      throw new ValidationError(errors);
    }
    const created = this.users.add({
      username: input.username.trim(),
      password: input.password,
      fullName: input.fullName.trim(),
      email: input.email.trim(),
      role: "PROFESSOR",
      admin: input.admin,
      active: true,
      studentNumber: null,
      mustChangePassword: true,
    });
    return this.users.toResponse(created);
  }

  async setAdmin(actor: Actor, userId: number, admin: boolean): Promise<UserResponse> {
    requireAdmin(actor);
    const user = this.users.find(userId);
    if (!user) throw new NotFoundError("User not found");
    if (user.role !== "PROFESSOR") throw new ValidationError({}, "Only professors can be administrators");
    if (!admin && user.id === actor.userId) throw new ValidationError({}, "You cannot remove your own administrator rights");
    if (!admin && user.admin && this.users.all().filter((u) => u.admin && u.active).length <= 1) {
      throw new ConflictError("The last active administrator cannot be removed", "LAST_ADMIN");
    }
    user.admin = admin;
    return this.users.toResponse(user);
  }
}
