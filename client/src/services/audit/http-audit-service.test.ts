import { describe, expect, it } from "vitest";
import { ForbiddenError } from "@/services/common/service-errors";
import { HttpAuditService } from "@/services/audit/http-audit-service";
import { dtoPolish, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };

describe("HttpAuditService", () => {
  it("reads one page of login attempts with the paging parameters", async () => {
    const api = fakeApi({ "GET /api/admin/audit/logins": () => ({ body: dtoPolish.loginPage }) });

    const page = await new HttpAuditService(api.client).listLogins(admin, 0, 20);

    expect(page.items[1]).toEqual({ username: "admin", success: false, address: "203.0.113.9", at: "2027-05-18T03:15:00Z" });
    expect(page.totalElements).toBe(2);
    expect(api.last().query.get("page")).toBe("0");
    expect(api.last().query.get("size")).toBe("20");
  });

  it("refuses non-admins with the server's 403", async () => {
    const api = fakeApi({ "GET /api/admin/audit/logins": () => ({ status: 403, body: { status: 403, code: "FORBIDDEN", message: "Access denied", fieldErrors: [] } }) });

    await expect(new HttpAuditService(api.client).listLogins(admin, 0, 20)).rejects.toBeInstanceOf(ForbiddenError);
  });
});
