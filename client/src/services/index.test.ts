import { describe, expect, it, vi } from "vitest";
import { HttpAuthService } from "@/services/auth/http-auth-service";
import { MockAuthService } from "@/services/auth/mock-auth-service";
import { HttpDefenceService } from "@/services/defence/http-defence-service";
import { HttpDeliverableService } from "@/services/deliverable/http-deliverable-service";
import { HttpEditionService } from "@/services/edition/http-edition-service";
import { MockEditionService } from "@/services/edition/mock-edition-service";
import { HttpGradingService } from "@/services/grading/http-grading-service";
import { HttpMinutesService } from "@/services/minutes/http-minutes-service";
import { HttpProjectService } from "@/services/project/http-project-service";
import { MockProjectService } from "@/services/project/mock-project-service";
import { HttpStudentService } from "@/services/student/http-student-service";
import { MockStudentService } from "@/services/student/mock-student-service";
import { HttpUserService } from "@/services/user/http-user-service";
import { createServices } from "@/services";
import type { RuntimeConfig } from "@/services/common/runtime-config";

const config = (dataSource: RuntimeConfig["dataSource"]): RuntimeConfig => ({ dataSource, apiBaseUrl: "http://api.test", requestTimeoutMs: 5000 });

describe("service switch", () => {
  it("uses only mocks for DATA_SOURCE=mock", () => {
    const services = createServices(config("mock"));

    expect(services.dataSource).toBe("mock");
    expect(services.auth).toBeInstanceOf(MockAuthService);
    expect(services.students).toBeInstanceOf(MockStudentService);
    expect(services.editions).toBeInstanceOf(MockEditionService);
    expect(services.projects).toBeInstanceOf(MockProjectService);
  });

  it("uses HTTP for every feature with DATA_SOURCE=api, with no mock fallback", () => {
    const fetchSpy = vi.spyOn(globalThis, "fetch");

    const services = createServices(config("api"));

    expect(services.dataSource).toBe("api");
    expect(services.auth).toBeInstanceOf(HttpAuthService);
    expect(services.users).toBeInstanceOf(HttpUserService);
    expect(services.students).toBeInstanceOf(HttpStudentService);
    expect(services.editions).toBeInstanceOf(HttpEditionService);
    expect(services.projects).toBeInstanceOf(HttpProjectService);
    expect(services.deliverables).toBeInstanceOf(HttpDeliverableService);
    expect(services.defences).toBeInstanceOf(HttpDefenceService);
    expect(services.grading).toBeInstanceOf(HttpGradingService);
    expect(services.minutes).toBeInstanceOf(HttpMinutesService);
    expect(fetchSpy).not.toHaveBeenCalled(); // nothing talks to the network until a screen asks
    fetchSpy.mockRestore();
  });

  it("uses the real clock in api mode and the fixed demo date in mock mode", () => {
    expect(createServices(config("mock")).clock.now().toISOString()).toBe("2027-05-20T09:00:00.000Z");
    expect(Math.abs(createServices(config("api")).clock.now().getTime() - Date.now())).toBeLessThan(1000);
  });
});
