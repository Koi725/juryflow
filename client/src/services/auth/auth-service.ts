import type { ChangePasswordRequest, LoginRequest, LoginResponse } from "@/types/auth/auth-types";
import type { UserResponse } from "@/types/user/user-types";

/**
 * Mirrors POST /api/auth/login, POST /api/auth/logout, GET /api/me and POST /api/me/password.
 * The implementation keeps the session token itself (in memory only): callers never handle it.
 */
export interface AuthService {
  login(request: LoginRequest): Promise<LoginResponse>;
  logout(): Promise<void>;
  me(): Promise<UserResponse>;
  changePassword(request: ChangePasswordRequest): Promise<void>;
  /** Called when the server rejects the session (expired or revoked token). */
  onSessionExpired(listener: () => void): () => void;
  /** Called when the server answers 403 PASSWORD_CHANGE_REQUIRED: the person must change the password first. */
  onPasswordChangeRequired(listener: () => void): () => void;
}
