import { describe, expect, it } from "vitest";
import { createMockServices } from "@/services";
import { ForbiddenError } from "@/services/common/service-errors";
import type { Actor } from "@/types/common/common-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };

describe("MockAuditService", () => {
  it("lists the newest attempts first, in pages", async () => {
    const { audit } = createMockServices();

    const first = await audit.listLogins(admin, 0, 4);
    const second = await audit.listLogins(admin, 1, 4);

    expect(first.items).toHaveLength(4);
    expect(first.totalElements).toBe(6);
    expect(first.totalPages).toBe(2);
    expect(second.items).toHaveLength(2);
    expect(first.items[0].at >= first.items[1].at).toBe(true);
  });

  it("records every sign-in attempt, failed or not", async () => {
    const { audit, auth } = createMockServices();
    await auth.login({ username: "ana", password: "wrong-password" }).catch(() => undefined);
    await auth.login({ username: "ana", password: "demo1234" });

    const page = await audit.listLogins(admin, 0, 5);

    expect(page.items.slice(0, 2).map((a) => `${a.username}:${a.success}`).sort()).toEqual(["ana:false", "ana:true"]);
  });

  it("is for administrators only", async () => {
    await expect(createMockServices().audit.listLogins(carlos, 0, 10)).rejects.toBeInstanceOf(ForbiddenError);
  });
});
