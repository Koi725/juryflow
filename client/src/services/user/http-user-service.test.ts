import { describe, expect, it } from "vitest";
import { HttpUserService } from "@/services/user/http-user-service";
import { dto, fakeApi } from "@/test-utils/fake-api";

describe("HttpUserService", () => {
  it("lists the active professors from /api/professors (open to every professor)", async () => {
    const api = fakeApi({ "GET /api/professors": () => ({ body: [dto.admin] }) });

    expect(await new HttpUserService(api.client).listProfessors()).toEqual([dto.admin]);
  });

  it("reads one user (admin only)", async () => {
    const api = fakeApi({ "GET /api/users/11": () => ({ body: dto.ana }) });

    expect((await new HttpUserService(api.client).getUser(11)).studentNumber).toBe("000001");
  });
});
