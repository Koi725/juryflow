import type { HttpClient } from "@/services/common/http-client";
import type { HealthService } from "@/services/health/health-service";
import type { HealthResponse } from "@/types/health/health-types";

/** GET /api/health needs no token. 503 (database down) and an unreachable server both mean "down". */
export class HttpHealthService implements HealthService {
  constructor(private readonly http: HttpClient) {}

  async isUp(): Promise<boolean> {
    try {
      const health = await this.http.request<HealthResponse>("GET", "/api/health", { authenticated: false });
      return health.status === "UP" && health.database === "UP";
    } catch {
      return false;
    }
  }
}
