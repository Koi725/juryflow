import type { AuditService } from "@/services/audit/audit-service";
import { requireAdmin } from "@/services/common/access";
import type { Actor, Page } from "@/types/common/common-types";
import type { LoginAttempt } from "@/types/audit/audit-types";

const MAX_PAGE_SIZE = 100;

export class MockAuditService implements AuditService {
  private attempts: LoginAttempt[];

  constructor(seed: LoginAttempt[]) {
    this.attempts = seed.map((attempt) => ({ ...attempt }));
  }

  /** Called by the mock auth service on every sign-in attempt. */
  record(attempt: LoginAttempt): void {
    this.attempts.push(attempt);
  }

  async listLogins(actor: Actor, page: number, size: number): Promise<Page<LoginAttempt>> {
    requireAdmin(actor);
    const newestFirst = [...this.attempts].sort((a, b) => b.at.localeCompare(a.at));
    const pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    return {
      items: newestFirst.slice(page * pageSize, page * pageSize + pageSize).map((attempt) => ({ ...attempt })),
      page,
      size: pageSize,
      totalElements: newestFirst.length,
      totalPages: Math.max(1, Math.ceil(newestFirst.length / pageSize)),
    };
  }
}
