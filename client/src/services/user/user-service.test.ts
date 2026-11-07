import { describe, expect, it } from "vitest";
import { MockUserStore } from "@/services/common/mock-user-store";
import { NotFoundError } from "@/services/common/service-errors";
import { MockUserService } from "@/services/user/mock-user-service";
import { userSeed } from "@/data/user/user-data";

describe("MockUserService", () => {
  const service = new MockUserService(new MockUserStore(userSeed));

  it("lists only professors", async () => {
    const professors = await service.listProfessors();

    expect(professors.map((p) => p.username)).toEqual(["marta", "carlos", "rui", "sofia"]);
    expect(professors.every((p) => p.role === "PROFESSOR")).toBe(true);
  });

  it("throws for an unknown user", async () => {
    await expect(service.getUser(999)).rejects.toBeInstanceOf(NotFoundError);
  });
});
