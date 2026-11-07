import { describe, expect, it, vi } from "vitest";
import { HttpAuthService } from "@/services/auth/http-auth-service";
import { UnauthorizedError, ValidationError } from "@/services/common/service-errors";
import { dto, fakeApi } from "@/test-utils/fake-api";

const loginBody = { token: "opaque-token", tokenType: "Bearer", expiresAt: "2026-11-07T20:00:00Z", user: dto.admin };
const apiError = (status: number, message: string) => ({ status, body: { timestamp: "2026-11-07T10:00:00Z", status, error: "x", message, path: "/x", fieldErrors: [] } });

describe("HttpAuthService", () => {
  it("logs in without a token, returns the DTO and then sends the bearer token", async () => {
    const api = fakeApi({
      "POST /api/auth/login": () => ({ body: loginBody }),
      "GET /api/me": () => ({ body: dto.admin }),
    });
    const service = new HttpAuthService(api.client);

    const response = await service.login({ username: "  admin ", password: "secret-pass" });

    expect(response).toEqual(loginBody);
    expect(api.calls[0].json).toEqual({ username: "admin", password: "secret-pass" });
    expect(api.calls[0].headers.Authorization).toBeUndefined();

    expect(await service.me()).toEqual(dto.admin);
    expect(api.last().headers.Authorization).toBe("Bearer opaque-token");
  });

  it("keeps the server's message for wrong credentials and stores no token", async () => {
    const api = fakeApi({ "POST /api/auth/login": () => apiError(401, "Invalid username or password") });
    const session = vi.fn();
    const service = new HttpAuthService(api.client);
    service.onSessionExpired(session);

    await expect(service.login({ username: "admin", password: "nope" })).rejects.toThrow("Invalid username or password");
    await expect(service.login({ username: "admin", password: "nope" })).rejects.toBeInstanceOf(UnauthorizedError);

    expect(api.client.hasToken()).toBe(false);
    expect(session).not.toHaveBeenCalled();
  });

  it("logs out on the server and forgets the token, even when the server call fails", async () => {
    const api = fakeApi({
      "POST /api/auth/login": () => ({ body: loginBody }),
      "POST /api/auth/logout": () => apiError(500, "Unexpected server error"),
    });
    const service = new HttpAuthService(api.client);
    await service.login({ username: "admin", password: "secret-pass" });

    await expect(service.logout()).rejects.toThrow("Unexpected server error");

    expect(api.last().path).toBe("/api/auth/logout");
    expect(api.last().headers.Authorization).toBe("Bearer opaque-token");
    expect(api.client.hasToken()).toBe(false);
  });

  it("does not call the server to log out without a session", async () => {
    const api = fakeApi({});

    await new HttpAuthService(api.client).logout();

    expect(api.calls).toHaveLength(0);
  });

  it("notifies the app when the server rejects the session", async () => {
    const api = fakeApi({ "GET /api/me": () => apiError(401, "Authentication required") }, { token: "expired" });
    const service = new HttpAuthService(api.client);
    const expired = vi.fn();
    service.onSessionExpired(expired);

    await expect(service.me()).rejects.toBeInstanceOf(UnauthorizedError);

    expect(expired).toHaveBeenCalledOnce();
    expect(api.client.hasToken()).toBe(false);
  });

  it("changes the password with the DTO body", async () => {
    const api = fakeApi({ "POST /api/me/password": () => ({ status: 204 }) }, { token: "t" });

    await new HttpAuthService(api.client).changePassword({ currentPassword: "old-password", newPassword: "new-password-1" });

    expect(api.last().json).toEqual({ currentPassword: "old-password", newPassword: "new-password-1" });
  });

  it("surfaces a rejected password change as a validation error with the server message", async () => {
    const api = fakeApi({ "POST /api/me/password": () => apiError(400, "Current password is incorrect") }, { token: "t" });

    const failure = await new HttpAuthService(api.client).changePassword({ currentPassword: "x", newPassword: "new-password-1" }).catch((e) => e);

    expect(failure).toBeInstanceOf(ValidationError);
    expect(failure.message).toBe("Current password is incorrect");
  });
});
