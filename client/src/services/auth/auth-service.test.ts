import { beforeEach, describe, expect, it } from "vitest";
import { FixedClock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import { UnauthorizedError, ValidationError } from "@/services/common/service-errors";
import { MockAuthService } from "@/services/auth/mock-auth-service";
import { DEMO_PASSWORD, userSeed } from "@/data/user/user-data";

describe("MockAuthService", () => {
  let service: MockAuthService;
  let clock: FixedClock;

  beforeEach(() => {
    clock = new FixedClock("2026-05-20T09:00:00Z");
    service = new MockAuthService(new MockUserStore(userSeed), clock);
  });

  it("logs a demo user in and returns the backend response shape", async () => {
    const response = await service.login({ username: "marta", password: DEMO_PASSWORD });

    expect(response.tokenType).toBe("Bearer");
    expect(response.token).toBeTruthy();
    expect(response.user).toEqual({
      id: 1,
      username: "marta",
      fullName: "Marta Costa",
      email: "marta@university.example",
      role: "PROFESSOR",
      admin: true,
    });
    expect(new Date(response.expiresAt).getTime()).toBeGreaterThan(clock.now().getTime());
    expect(response.user).not.toHaveProperty("password");
  });

  it("rejects a wrong password and an unknown user with the same message", async () => {
    await expect(service.login({ username: "ana", password: "nope" })).rejects.toThrow("Invalid username or password");
    await expect(service.login({ username: "ghost", password: DEMO_PASSWORD })).rejects.toBeInstanceOf(UnauthorizedError);
  });

  it("validates blank fields", async () => {
    await expect(service.login({ username: " ", password: "" })).rejects.toBeInstanceOf(ValidationError);
  });

  it("resolves a token with me and forgets it after logout", async () => {
    const { token } = await service.login({ username: "ana", password: DEMO_PASSWORD });

    expect((await service.me(token)).username).toBe("ana");

    await service.logout(token);
    await expect(service.me(token)).rejects.toBeInstanceOf(UnauthorizedError);
  });

  it("rejects an expired token", async () => {
    const { token } = await service.login({ username: "ana", password: DEMO_PASSWORD });

    clock.set("2026-05-21T09:00:00Z");

    await expect(service.me(token)).rejects.toBeInstanceOf(UnauthorizedError);
  });
});
