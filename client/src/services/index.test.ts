import { describe, expect, it, vi } from "vitest";
import { HttpAuthService } from "@/services/auth/http-auth-service";
import { MockAuthService } from "@/services/auth/mock-auth-service";
import { HttpEditionService } from "@/services/edition/http-edition-service";
import { MockEditionService } from "@/services/edition/mock-edition-service";
import { MockProjectService } from "@/services/project/mock-project-service";
import { HttpStudentService } from "@/services/student/http-student-service";
import { MockStudentService } from "@/services/student/mock-student-service";
import { createServices, MOCK_ONLY_FEATURES } from "@/services";
import type { RuntimeConfig } from "@/services/common/runtime-config";

const config = (dataSource: RuntimeConfig["dataSource"]): RuntimeConfig => ({ dataSource, apiBaseUrl: "http://api.test", requestTimeoutMs: 5000 });

describe("service switch", () => {
  it("uses only mocks for DATA_SOURCE=mock", () => {
    const services = createServices(config("mock"));

    expect(services.dataSource).toBe("mock");
    expect(services.auth).toBeInstanceOf(MockAuthService);
    expect(services.students).toBeInstanceOf(MockStudentService);
    expect(services.editions).toBeInstanceOf(MockEditionService);
  });

  it("uses HTTP for auth, students and editions with DATA_SOURCE=api, and keeps the rest on the mock", () => {
    const fetchSpy = vi.spyOn(globalThis, "fetch");

    const services = createServices(config("api"));

    expect(services.dataSource).toBe("api");
    expect(services.auth).toBeInstanceOf(HttpAuthService);
    expect(services.students).toBeInstanceOf(HttpStudentService);
    expect(services.editions).toBeInstanceOf(HttpEditionService);
    expect(services.projects).toBeInstanceOf(MockProjectService);
    expect(fetchSpy).not.toHaveBeenCalled(); // nothing talks to the network until a screen asks
    fetchSpy.mockRestore();
  });

  it("documents which features have no endpoints yet", () => {
    expect(MOCK_ONLY_FEATURES).toEqual(["professor list", "projects", "deliverables", "defences", "grading", "minutes"]);
  });
});
