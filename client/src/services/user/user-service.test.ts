import { describe, expect, it } from "vitest";
import { createMockServices } from "@/services";
import { ConflictError, ForbiddenError, ValidationError } from "@/services/common/service-errors";
import type { Actor } from "@/types/common/common-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const input = { username: "new.prof", password: "long-enough-1", fullName: "New Professor", email: "new.prof@university.example", admin: false };

describe("MockUserService", () => {
  it("lists active professors for the pickers and every professor for the admin", async () => {
    const { users } = createMockServices();
    await users.setAdmin(admin, 2, true);

    expect((await users.listProfessors()).length).toBeGreaterThanOrEqual(3);
    const page = await users.listAllProfessors(0, 2);
    expect(page.items).toHaveLength(2);
    expect(page.totalElements).toBeGreaterThanOrEqual(3);
    expect(page.items.every((user) => user.role === "PROFESSOR")).toBe(true);
  });

  it("creates a professor who must change the password, and refuses a taken username", async () => {
    const { users, auth } = createMockServices();

    const created = await users.createProfessor(admin, input);

    expect(created).toMatchObject({ role: "PROFESSOR", admin: false, mustChangePassword: true });
    expect((await auth.login({ username: "new.prof", password: "long-enough-1" })).user.mustChangePassword).toBe(true);
    await expect(users.createProfessor(admin, input)).rejects.toBeInstanceOf(ConflictError);
  });

  it("validates a new professor and refuses non-admins", async () => {
    const { users } = createMockServices();

    const failure = (await users.createProfessor(admin, { ...input, email: "nope", password: "short" }).catch((e: unknown) => e)) as ValidationError;
    expect(Object.keys(failure.fieldErrors).sort()).toEqual(["email", "password"]);
    await expect(users.createProfessor(carlos, input)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("grants and revokes administrator rights", async () => {
    const { users } = createMockServices();

    expect((await users.setAdmin(admin, 2, true)).admin).toBe(true);
    expect((await users.setAdmin(admin, 2, false)).admin).toBe(false);
    await expect(users.setAdmin(carlos, 2, true)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("does not let an admin revoke their own rights, nor change a student", async () => {
    const { users } = createMockServices();

    await expect(users.setAdmin(admin, 1, false)).rejects.toBeInstanceOf(ValidationError);
    await expect(users.setAdmin(admin, 11, true)).rejects.toBeInstanceOf(ValidationError);
  });

  it("never removes the last administrator", async () => {
    const { users } = createMockServices();
    await users.setAdmin(admin, 2, true);
    await users.setAdmin({ userId: 2, role: "PROFESSOR", admin: true }, 1, false);

    await expect(users.setAdmin({ userId: 1, role: "PROFESSOR", admin: true }, 2, false)).rejects.toMatchObject({ code: "LAST_ADMIN" });
  });
});
