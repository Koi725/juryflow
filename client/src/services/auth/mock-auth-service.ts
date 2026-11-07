import type { AuthService } from "@/services/auth/auth-service";
import type { Clock } from "@/services/common/clock";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { validateLogin } from "@/services/auth/auth-validation";
import { UnauthorizedError, ValidationError } from "@/services/common/service-errors";
import type { LoginRequest, LoginResponse } from "@/types/auth/auth-types";
import type { UserResponse } from "@/types/user/user-types";

const TOKEN_TTL_MS = 8 * 60 * 60 * 1000;
const INVALID_CREDENTIALS = "Invalid username or password";

export class MockAuthService implements AuthService {
  private sessions = new Map<string, { userId: number; expiresAt: number }>();
  private counter = 0;

  constructor(
    private readonly users: MockUserStore,
    private readonly clock: Clock,
  ) {}

  async login(request: LoginRequest): Promise<LoginResponse> {
    const errors = validateLogin(request);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const user = this.users.findByUsername(request.username.trim());
    if (!user || !user.active || user.password !== request.password) {
      throw new UnauthorizedError(INVALID_CREDENTIALS);
    }

    const expiresAt = this.clock.now().getTime() + TOKEN_TTL_MS;
    this.counter += 1;
    const token = `mock-token-${user.id}-${this.counter}`;
    this.sessions.set(token, { userId: user.id, expiresAt });
    return {
      token,
      tokenType: "Bearer",
      expiresAt: new Date(expiresAt).toISOString(),
      user: this.users.toResponse(user),
    };
  }

  async logout(token: string): Promise<void> {
    this.sessions.delete(token);
  }

  async me(token: string): Promise<UserResponse> {
    const session = this.sessions.get(token);
    const user = session && session.expiresAt > this.clock.now().getTime() ? this.users.find(session.userId) : undefined;
    if (!user || !user.active) throw new UnauthorizedError();
    return this.users.toResponse(user);
  }
}
