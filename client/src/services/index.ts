/**
 * The one place where service implementations are chosen (components never import an implementation).
 *
 * DATA_SOURCE = "mock": everything runs in memory (state resets on reload). Used by tests and offline demos.
 * DATA_SOURCE = "api":  every feature talks to the Spring Boot server through the HTTP client. There are no mock fallbacks.
 */
import { DEMO_NOW } from "@/data/common/common-data";
import { defenceSeed, sessionSeed } from "@/data/defence/defence-data";
import { ACTIVE_EDITION_ID, comparisonSeed, courseSeed, criterionSeed, editionSeed, milestoneSeed, scaleSeed } from "@/data/edition/edition-data";
import { scoreSeed } from "@/data/grading/grading-data";
import { eventSeed, projectSeed } from "@/data/project/project-data";
import { submissionSeed } from "@/data/deliverable/deliverable-data";
import { userSeed } from "@/data/user/user-data";
import type { AuthService } from "@/services/auth/auth-service";
import { MockAuthService } from "@/services/auth/mock-auth-service";
import { FixedClock, SystemClock, type Clock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import type { Actor } from "@/types/common/common-types";
import type { DefenceService } from "@/services/defence/defence-service";
import { MockDefenceService } from "@/services/defence/mock-defence-service";
import type { DeliverableService } from "@/services/deliverable/deliverable-service";
import { MockDeliverableService } from "@/services/deliverable/mock-deliverable-service";
import type { EditionService } from "@/services/edition/edition-service";
import { MockEditionService } from "@/services/edition/mock-edition-service";
import type { HealthService } from "@/services/health/health-service";
import { HttpHealthService } from "@/services/health/http-health-service";
import { MockHealthService } from "@/services/health/mock-health-service";
import type { AuditService } from "@/services/audit/audit-service";
import { HttpAuditService } from "@/services/audit/http-audit-service";
import { MockAuditService } from "@/services/audit/mock-audit-service";
import { loginAttemptSeed } from "@/data/audit/audit-data";
import type { GradingService } from "@/services/grading/grading-service";
import { MockGradingService } from "@/services/grading/mock-grading-service";
import type { MinutesService } from "@/services/minutes/minutes-service";
import { MockMinutesService } from "@/services/minutes/mock-minutes-service";
import { MockProjectService } from "@/services/project/mock-project-service";
import type { ProjectService } from "@/services/project/project-service";
import { MockStudentService } from "@/services/student/mock-student-service";
import type { StudentService } from "@/services/student/student-service";
import { MockUserService } from "@/services/user/mock-user-service";
import type { UserService } from "@/services/user/user-service";
import { HttpAuthService } from "@/services/auth/http-auth-service";
import { HttpClient } from "@/services/common/http-client";
import { resolveRuntimeConfig, type DataSource, type RuntimeConfig } from "@/services/common/runtime-config";
import { HttpDefenceService } from "@/services/defence/http-defence-service";
import { HttpDeliverableService } from "@/services/deliverable/http-deliverable-service";
import { HttpEditionService } from "@/services/edition/http-edition-service";
import { HttpGradingService } from "@/services/grading/http-grading-service";
import { HttpMinutesService } from "@/services/minutes/http-minutes-service";
import { HttpProjectService } from "@/services/project/http-project-service";
import { HttpStudentService } from "@/services/student/http-student-service";
import { HttpUserService } from "@/services/user/http-user-service";

export type Services = {
  /** Where the data comes from. */
  dataSource: DataSource;
  /** The app's "now". The mock uses a fixed demo date; the real client uses the system clock. */
  clock: Clock;
  auth: AuthService;
  health: HealthService;
  audit: AuditService;
  users: UserService;
  students: StudentService;
  editions: EditionService;
  projects: ProjectService;
  deliverables: DeliverableService;
  defences: DefenceService;
  grading: GradingService;
  minutes: MinutesService;
};

/** Used only inside the mock, to read an official final grade. */
const SYSTEM_ACTOR: Actor = { userId: 0, role: "PROFESSOR", admin: true };

export function createMockServices(): Services {
  const clock = new FixedClock(DEMO_NOW);
  const userStore = new MockUserStore(userSeed);
  const projects = new MockProjectService(projectSeed, eventSeed, userStore, clock, ACTIVE_EDITION_ID);

  const editions = new MockEditionService({
    courses: courseSeed,
    editions: editionSeed,
    milestones: milestoneSeed,
    criteria: criterionSeed,
    scales: scaleSeed,
    activeEditionId: ACTIVE_EDITION_ID,
    comparisons: comparisonSeed,
  });

  const audit = new MockAuditService(loginAttemptSeed);
  const defences = new MockDefenceService(defenceSeed, sessionSeed, projects, userStore, clock);
  const grading = new MockGradingService(scoreSeed, projects, defences, editions, userStore);
  editions.setLockProbe((editionId) => grading.hasSubmittedSheet(editionId));
  projects.setGradeProbe(async (projectId, studentId) => {
    const finals = grading.finalsFor(await grading.getSheet(SYSTEM_ACTOR, projectId));
    return finals.find((entry) => entry.student.id === studentId)?.finalGrade ?? null;
  });

  const students = new MockStudentService(userStore, {
    [ACTIVE_EDITION_ID]: userSeed.filter((user) => user.role === "STUDENT").map((user) => user.id),
  });
  editions.setUsageProbe((editionId) => students.hasEnrolments(editionId) || projects.all().some((project) => project.editionId === editionId));
  const deliverables = new MockDeliverableService(submissionSeed, projects, editions, userStore, clock);
  projects.setAwaitingReviewProbe((projectId) => deliverables.hasUnacknowledged(projectId));

  return {
    dataSource: "mock",
    clock,
    auth: new MockAuthService(userStore, clock, (attempt) => audit.record(attempt)),
    health: new MockHealthService(),
    audit,
    users: new MockUserService(userStore),
    students,
    editions,
    projects,
    deliverables,
    defences,
    grading,
    minutes: new MockMinutesService(projects, defences, grading, editions, userStore),
  };
}

const MOCK_CONFIG: RuntimeConfig = { dataSource: "mock", apiBaseUrl: "", requestTimeoutMs: 15_000 };

/** Every service over HTTP, sharing one client (and so one session token). */
export function createHttpServices(config: RuntimeConfig): Services {
  const http = new HttpClient({ baseUrl: config.apiBaseUrl, timeoutMs: config.requestTimeoutMs });
  return {
    dataSource: "api",
    clock: new SystemClock(),
    auth: new HttpAuthService(http),
    health: new HttpHealthService(http),
    audit: new HttpAuditService(http),
    users: new HttpUserService(http),
    students: new HttpStudentService(http),
    editions: new HttpEditionService(http),
    projects: new HttpProjectService(http),
    deliverables: new HttpDeliverableService(http),
    defences: new HttpDefenceService(http),
    grading: new HttpGradingService(http),
    minutes: new HttpMinutesService(http),
  };
}

/** Builds the services for a data source. */
export function createServices(config: RuntimeConfig = MOCK_CONFIG): Services {
  return config.dataSource === "api" ? createHttpServices(config) : createMockServices();
}

let current: Services | undefined;

export function getServices(): Services {
  current ??= createServices(resolveRuntimeConfig());
  return current;
}

/** Drops all in-memory state (used by tests). */
export function resetServices(): void {
  current = undefined;
}
