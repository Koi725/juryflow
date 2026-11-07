import type { AuthService } from "@/services/auth/auth-service";
import { validateLogin } from "@/services/auth/auth-validation";
import type { Clock } from "@/services/common/clock";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { UnauthorizedError, ValidationError } from "@/services/common/service-errors";
import type { ChangePasswordRequest, LoginRequest, LoginResponse } from "@/types/auth/auth-types";
import type { LoginAttempt } from "@/types/audit/audit-types";
import type { UserResponse } from "@/types/user/user-types";

const TOKEN_TTL_MS = 8 * 60 * 60 * 1000;
const INVALID_CREDENTIALS = "Invalid username or password";

export class MockAuthService implements AuthService {
  private sessions = new Map<string, { userId: number; expiresAt: number }>();
  private currentToken: string | null = null;
  private counter = 0;

  constructor(
    private readonly users: MockUserStore,
    private readonly clock: Clock,
    private readonly onAttempt: (attempt: LoginAttempt) => void = () => undefined,
  ) {}

  async login(request: LoginRequest): Promise<LoginResponse> {
    const errors = validateLogin(request);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const user = this.users.findByUsername(request.username.trim());
    const attempt = { username: request.username.trim(), address: "127.0.0.1", at: this.clock.now().toISOString() };
    if (!user || !user.active || user.password !== request.password) {
      this.onAttempt({ ...attempt, success: false, failureReason: !user ? "UNKNOWN_USER" : !user.active ? "INACTIVE_USER" : "WRONG_PASSWORD" });
      throw new UnauthorizedError(INVALID_CREDENTIALS);
    }
    this.onAttempt({ ...attempt, success: true });

    const expiresAt = this.clock.now().getTime() + TOKEN_TTL_MS;
    this.counter += 1;
    const token = `mock-token-${user.id}-${this.counter}`;
    this.sessions.set(token, { userId: user.id, expiresAt });
    this.currentToken = token;
    return {
      token,
      tokenType: "Bearer",
      expiresAt: new Date(expiresAt).toISOString(),
      user: this.users.toResponse(user),
    };
  }

  async logout(): Promise<void> {
    if (this.currentToken) this.sessions.delete(this.currentToken);
    this.currentToken = null;
  }

  async me(): Promise<UserResponse> {
    return this.users.toResponse(this.requireUser());
  }

  async changePassword(request: ChangePasswordRequest): Promise<void> {
    const user = this.requireUser();
    if (user.password !== request.currentPassword) throw new ValidationError({}, "Current password is incorrect");
    if (request.newPassword.length < 8 || request.newPassword.length > 72) {
      throw new ValidationError({ newPassword: "size must be between 8 and 72" });
    }
    if (request.currentPassword === request.newPassword) throw new ValidationError({}, "New password must differ from the current password");
    this.users.setPassword(user.id, request.newPassword);
  }

  onSessionExpired(): () => void {
    return () => undefined; // the mock session never expires on its own
  }

  onPasswordChangeRequired(): () => void {
    return () => undefined; // the mock does not block other calls while a password change is pending
  }

  private requireUser() {
    const session = this.currentToken ? this.sessions.get(this.currentToken) : undefined;
    const user = session && session.expiresAt > this.clock.now().getTime() ? this.users.find(session.userId) : undefined;
    if (!user || !user.active) throw new UnauthorizedError();
    return user;
  }
}
