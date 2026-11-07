import type { AuthService } from "@/services/auth/auth-service";
import type { HttpClient } from "@/services/common/http-client";
import type { ChangePasswordRequest, LoginRequest, LoginResponse } from "@/types/auth/auth-types";
import type { UserResponse } from "@/types/user/user-types";

/** Talks to /api/auth/* and /api/me*. Holds the session token (in memory only) in the HTTP client. */
export class HttpAuthService implements AuthService {
  constructor(private readonly http: HttpClient) {}

  async login(request: LoginRequest): Promise<LoginResponse> {
    const response = await this.http.post<LoginResponse>("/api/auth/login", {
      json: { username: request.username.trim(), password: request.password },
      authenticated: false,
    });
    this.http.setToken(response.token);
    return response;
  }

  async logout(): Promise<void> {
    try {
      if (this.http.hasToken()) await this.http.post<void>("/api/auth/logout");
    } finally {
      this.http.setToken(null);
    }
  }

  me(): Promise<UserResponse> {
    return this.http.get<UserResponse>("/api/me");
  }

  async changePassword(request: ChangePasswordRequest): Promise<void> {
    await this.http.post<void>("/api/me/password", {
      json: { currentPassword: request.currentPassword, newPassword: request.newPassword },
    });
  }

  onSessionExpired(listener: () => void): () => void {
    return this.http.onUnauthorized(listener);
  }

  onPasswordChangeRequired(listener: () => void): () => void {
    return this.http.onPasswordChangeRequired(listener);
  }
}
