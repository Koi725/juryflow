import type { HealthService } from "@/services/health/health-service";

/** The mock is always there. */
export class MockHealthService implements HealthService {
  async isUp(): Promise<boolean> {
    return true;
  }
}
