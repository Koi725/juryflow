import type { Actor, Page } from "@/types/common/common-types";
import type { LoginAttempt } from "@/types/audit/audit-types";

/** Admin only: who tried to sign in, from where, and whether it worked (newest first). */
export interface AuditService {
  listLogins(actor: Actor, page: number, size: number): Promise<Page<LoginAttempt>>;
}
