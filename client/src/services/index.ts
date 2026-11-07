/**
 * The one place where service implementations are chosen.
 * Today everything is backed by in-memory mocks (state resets on reload).
 * To talk to the Spring Boot API, build HTTP implementations of the same interfaces here.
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
import { FixedClock, type Clock } from "@/services/common/clock";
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
import type { Actor } from "@/types/common/common-types";

export type Services = {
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

export function createServices(): Services {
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

  return {
    clock,
    auth: new MockAuthService(userStore, clock),
    users: new MockUserService(userStore),
    students: new MockStudentService(userStore),
    editions,
    projects,
    deliverables: new MockDeliverableService(submissionSeed, projects, editions, userStore, clock),
    defences,
    grading,
    minutes: new MockMinutesService(projects, defences, grading, editions),
  };
}

let current: Services | undefined;

export function getServices(): Services {
  current ??= createServices();
  return current;
}

/** Drops all in-memory state (used by tests). */
export function resetServices(): void {
  current = undefined;
}
