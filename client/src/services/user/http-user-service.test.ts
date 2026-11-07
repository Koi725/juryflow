import { describe, expect, it } from "vitest";
import { ConflictError, ValidationError } from "@/services/common/service-errors";
import { HttpUserService } from "@/services/user/http-user-service";
import { dto, dtoPolish, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const error = (status: number, code: string, message: string, fieldErrors: { field: string; message: string }[] = []) => ({ status, body: { status, code, message, fieldErrors } });

describe("HttpUserService", () => {
  it("lists the active professors from /api/professors (open to every professor)", async () => {
    const api = fakeApi({ "GET /api/professors": () => ({ body: [dto.admin] }) });

    expect(await new HttpUserService(api.client).listProfessors()).toEqual([dto.admin]);
  });

  it("reads one user (admin only)", async () => {
    const api = fakeApi({ "GET /api/users/11": () => ({ body: dto.ana }) });

    expect((await new HttpUserService(api.client).getUser(11)).studentNumber).toBe("000001");
  });

  it("lists every professor account, active or not, one page at a time", async () => {
    const page = { items: [dto.admin, dtoPolish.professor], page: 0, size: 20, totalElements: 2, totalPages: 1 };
    const api = fakeApi({ "GET /api/users": () => ({ body: page }) });

    expect((await new HttpUserService(api.client).listAllProfessors(0, 20)).items).toHaveLength(2);
    expect(api.last().query.get("role")).toBe("PROFESSOR");
    expect(api.last().query.get("size")).toBe("20");
    expect(api.last().query.has("active")).toBe(false);
  });

  it("creates a professor with trimmed text and the admin flag", async () => {
    const api = fakeApi({ "POST /api/users/professors": () => ({ status: 201, body: dtoPolish.professor }) });

    const created = await new HttpUserService(api.client).createProfessor(admin, { username: " rui ", password: "long-enough-1", fullName: " Rui Alves ", email: " rui@university.example ", admin: true });

    expect(created.username).toBe("rui");
    expect(api.last().json).toEqual({ username: "rui", password: "long-enough-1", fullName: "Rui Alves", email: "rui@university.example", admin: true });
  });

  it("reports a taken username as a conflict and bad input as field errors", async () => {
    const taken = fakeApi({ "POST /api/users/professors": () => error(409, "CONFLICT", "Username already taken") });
    const bad = fakeApi({ "POST /api/users/professors": () => error(400, "VALIDATION_FAILED", "Validation failed", [{ field: "email", message: "must be a well-formed email address" }]) });
    const input = { username: "rui", password: "long-enough-1", fullName: "Rui", email: "x", admin: false };

    await expect(new HttpUserService(taken.client).createProfessor(admin, input)).rejects.toBeInstanceOf(ConflictError);
    const failure = (await new HttpUserService(bad.client).createProfessor(admin, input).catch((e: unknown) => e)) as ValidationError;
    expect(failure.fieldErrors).toEqual({ email: "must be a well-formed email address" });
  });

  it("grants and revokes admin rights with PUT /api/users/{id}/admin", async () => {
    const api = fakeApi({ "PUT /api/users/3/admin": (request) => ({ body: { ...dtoPolish.professor, admin: (request.json as { admin: boolean }).admin } }) });
    const service = new HttpUserService(api.client);

    expect((await service.setAdmin(admin, 3, true)).admin).toBe(true);
    expect(api.last().json).toEqual({ admin: true });
    expect((await service.setAdmin(admin, 3, false)).admin).toBe(false);
  });

  it("keeps the code of LAST_ADMIN", async () => {
    const api = fakeApi({ "PUT /api/users/3/admin": () => error(409, "LAST_ADMIN", "The last administrator cannot be removed") });

    const failure = (await new HttpUserService(api.client).setAdmin(admin, 3, false).catch((e: unknown) => e)) as ConflictError;

    expect(failure.code).toBe("LAST_ADMIN");
  });
});
