import type { HttpClient } from "@/services/common/http-client";
import type { AuditService } from "@/services/audit/audit-service";
import type { Actor, Page } from "@/types/common/common-types";
import type { LoginAttempt } from "@/types/audit/audit-types";

/** GET /api/admin/audit/logins (admin). */
export class HttpAuditService implements AuditService {
  constructor(private readonly http: HttpClient) {}

  listLogins(_actor: Actor, page: number, size: number): Promise<Page<LoginAttempt>> {
    return this.http.get<Page<LoginAttempt>>("/api/admin/audit/logins", { page, size });
  }
}
