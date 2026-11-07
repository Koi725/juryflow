import type { LoginRequest, LoginResponse } from "@/types/auth/auth-types";
import type { UserResponse } from "@/types/user/user-types";

/** Mirrors POST /api/auth/login, POST /api/auth/logout and GET /api/me. */
export interface AuthService {
  login(request: LoginRequest): Promise<LoginResponse>;
  logout(token: string): Promise<void>;
  me(token: string): Promise<UserResponse>;
}
