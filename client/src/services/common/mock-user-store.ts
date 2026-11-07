import type { Role, UserRecord, UserResponse } from "@/types/user/user-types";
import type { PersonRef } from "@/types/common/common-types";

/** In-memory accounts shared by the mock auth, user and student services. */
export class MockUserStore {
  private users: UserRecord[];

  constructor(seed: UserRecord[]) {
    this.users = seed.map((user) => ({ ...user }));
  }

  all(): UserRecord[] {
    return this.users.map((user) => ({ ...user }));
  }

  find(id: number): UserRecord | undefined {
    return this.users.find((user) => user.id === id);
  }

  findByUsername(username: string): UserRecord | undefined {
    return this.users.find((user) => user.username === username);
  }

  byRole(role: Role): UserRecord[] {
    return this.users.filter((user) => user.role === role).map((user) => ({ ...user }));
  }

  add(user: Omit<UserRecord, "id">): UserRecord {
    const created = { ...user, id: Math.max(0, ...this.users.map((u) => u.id)) + 1 };
    this.users.push(created);
    return { ...created };
  }

  personRef(id: number): PersonRef {
    const user = this.find(id);
    return { id, fullName: user ? user.fullName : `User ${id}` };
  }

  toResponse(user: UserRecord): UserResponse {
    return {
      id: user.id,
      username: user.username,
      fullName: user.fullName,
      email: user.email,
      role: user.role,
      admin: user.admin,
      active: user.active,
      studentNumber: user.studentNumber,
      mustChangePassword: user.mustChangePassword,
    };
  }

  setPassword(id: number, password: string): void {
    const user = this.find(id);
    if (user) {
      user.password = password;
      user.mustChangePassword = false;
    }
  }

  setActive(id: number, active: boolean): UserRecord | undefined {
    const user = this.find(id);
    if (user) user.active = active;
    return user ? { ...user } : undefined;
  }
}
