/**
 * The one place where service implementations are chosen (components never import an implementation).
 *
 * DATA_SOURCE = "mock": everything runs in memory (state resets on reload). Used by tests and offline demos.
 * DATA_SOURCE = "api":  every feature talks to the Spring Boot server through the HTTP client. There are no mock fallbacks.
 */
import { DEMO_NOW } from "@/data/common/common-data";
import { defenceSeed, sessionSeed } from "@/data/defence/defence-data";
import { ACTIVE_EDITION_ID, archivedComparisons, courseSeed, criterionSeed, editionSeed, milestoneSeed, scaleSeed } from "@/data/edition/edition-data";
import { scoreSeed } from "@/data/grading/grading-data";
import { eventSeed, projectSeed } from "@/data/project/project-data";
import { submissionSeed } from "@/data/deliverable/deliverable-data";
import { userSeed } from "@/data/user/user-data";
import type { AuthService } from "@/services/auth/auth-service";
import { MockAuthService } from "@/services/auth/mock-auth-service";
import { FixedClock, SystemClock, type Clock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import type { DefenceService } from "@/services/defence/defence-service";
import { MockDefenceService } from "@/services/defence/mock-defence-service";
import type { DeliverableService } from "@/services/deliverable/deliverable-service";
import { MockDeliverableService } from "@/services/deliverable/mock-deliverable-service";
import type { EditionService } from "@/services/edition/edition-service";
import { MockEditionService } from "@/services/edition/mock-edition-service";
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
import type { Actor } from "@/types/common/common-types";

export type Services = {
  /** Where the data comes from. */
  dataSource: DataSource;
  /** The app's "now". The mock uses a fixed demo date; the real client uses the system clock. */
  clock: Clock;
  auth: AuthService;
  users: UserService;
  students: StudentService;
  editions: EditionService;
  projects: ProjectService;
  deliverables: DeliverableService;
  defences: DefenceService;
  grading: GradingService;
  minutes: MinutesService;
};

/** Used only to compute the edition comparison figures in the mock. */
const SYSTEM_ACTOR: Actor = { userId: 0, role: "PROFESSOR", admin: true };

export function createMockServices(): Services {
  const clock = new FixedClock(DEMO_NOW);
  const userStore = new MockUserStore(userSeed);
  const projects = new MockProjectService(projectSeed, eventSeed, userStore, clock, ACTIVE_EDITION_ID);

  // The grading service needs the edition criteria, and the edition comparison needs grades: tie the knot lazily.
  let grading: MockGradingService | undefined;
  const editions = new MockEditionService(
    {
      courses: courseSeed,
      editions: editionSeed,
      milestones: milestoneSeed,
      criteria: criterionSeed,
      scales: scaleSeed,
      activeEditionId: ACTIVE_EDITION_ID,
      archived: archivedComparisons,
    },
    async () => {
      const all = projects.all();
      const graded = all.filter((p) => p.state === "GRADED" || p.state === "CLOSED");
      const finals: number[] = [];
      for (const project of graded) {
        const grades = await grading!.getFinalGrades(SYSTEM_ACTOR, project.id);
        for (const grade of grades) if (grade.finalGrade !== null) finals.push(grade.finalGrade);
      }
      return {
        projects: all.length,
        closed: all.filter((p) => p.state === "CLOSED").length,
        averageFinalGrade: finals.length === 0 ? null : finals.reduce((a, b) => a + b, 0) / finals.length,
      };
    },
  );

  const defences = new MockDefenceService(defenceSeed, sessionSeed, projects, userStore, clock);
  grading = new MockGradingService(scoreSeed, projects, defences, editions, userStore);

  const deliverables = new MockDeliverableService(submissionSeed, projects, editions, userStore, clock);
  projects.setAwaitingReviewProbe((projectId) => deliverables.hasUnacknowledged(projectId));

  return {
    dataSource: "mock",
    clock,
    auth: new MockAuthService(userStore, clock),
    users: new MockUserService(userStore),
    students: new MockStudentService(userStore, {
      [ACTIVE_EDITION_ID]: userSeed.filter((user) => user.role === "STUDENT").map((user) => user.id),
    }),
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
