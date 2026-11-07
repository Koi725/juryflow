import { vi } from "vitest";
import { HttpClient } from "@/services/common/http-client";

export type FakeRequest = {
  method: string;
  path: string;
  query: URLSearchParams;
  headers: Record<string, string>;
  /** Parsed JSON body, when there is one. */
  json: unknown;
  form: FormData | null;
};

export type FakeResponse = {
  status?: number;
  body?: unknown;
  /** A non-JSON body such as a file; `headers` are added to the response. */
  raw?: { content: string; contentType: string };
  headers?: Record<string, string>;
};

/** Handlers keyed by "METHOD /path". Unknown routes answer 404 like the server's ApiError. */
export type FakeRoutes = Record<string, (request: FakeRequest) => FakeResponse | void>;

export function fakeApi(routes: FakeRoutes, options: { token?: string } = {}) {
  const calls: FakeRequest[] = [];

  const fetchImpl = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), "http://api.test");
    const headers = (init?.headers ?? {}) as Record<string, string>;
    const body = init?.body;
    const request: FakeRequest = {
      method: init?.method ?? "GET",
      path: url.pathname,
      query: url.searchParams,
      headers,
      json: typeof body === "string" ? JSON.parse(body) : null,
      form: body instanceof FormData ? body : null,
    };
    calls.push(request);

    const handler = routes[`${request.method} ${request.path}`] as FakeRoutes[string] | undefined;
    const result: FakeResponse = handler
      ? (handler(request) ?? {})
      : { status: 404, body: { status: 404, code: "NOT_FOUND", message: "Resource not found", fieldErrors: [] } };
    const status = result.status ?? 200;
    if (result.raw) return new Response(result.raw.content, { status, headers: { "Content-Type": result.raw.contentType, ...result.headers } });
    if (status === 204 || result.body === undefined) return new Response(null, { status: status === 200 ? 204 : status });
    return new Response(JSON.stringify(result.body), { status, headers: { "Content-Type": "application/json", ...result.headers } });
  });

  const client = new HttpClient({ baseUrl: "http://api.test", timeoutMs: 5000, fetchImpl: fetchImpl as unknown as typeof fetch });
  if (options.token) client.setToken(options.token);
  return { client, calls, last: () => calls[calls.length - 1] };
}

/** JSON exactly as the Spring Boot DTO records serialise. */
export const dto = {
  admin: { id: 1, username: "admin", fullName: "Administrator", email: "admin@juryflow.local", role: "PROFESSOR", admin: true, active: true, studentNumber: null, mustChangePassword: false },
  ana: { id: 11, username: "ana", fullName: "Ana Silva", email: "ana@students.example", role: "STUDENT", admin: false, active: true, studentNumber: "000001", mustChangePassword: false },
  bruno: { id: 12, username: "bruno", fullName: "Bruno Santos", email: "bruno@students.example", role: "STUDENT", admin: false, active: false, studentNumber: "000002", mustChangePassword: false },
  edition2027: { id: 2, courseId: 1, courseCode: "PROJ", courseName: "Project course", academicYear: "2026/2027" },
  edition2026: { id: 1, courseId: 1, courseCode: "PROJ", courseName: "Project course", academicYear: "2025/2026" },
  labEdition: { id: 3, courseId: 2, courseCode: "LAB", courseName: "Laboratory project", academicYear: "2026/2027" },
  milestone: { id: 5, editionId: 2, name: "Milestone 1", description: "First deliverable", deadline: "2027-03-01T23:59:00Z", position: 1, type: "INTERMEDIATE" },
  milestoneFinal: { id: 6, editionId: 2, name: "Final submission", description: "Report and source code", deadline: "2027-05-31T23:59:00Z", position: 2, type: "FINAL" },
  criterion: { id: 8, editionId: 2, name: "Report", weight: 60, scaleMin: 0, scaleMax: 20, position: 1 },
  criterion2: { id: 9, editionId: 2, name: "Defence", weight: 40.5, scaleMin: 0, scaleMax: 20, position: 2 },
};

const ana = { id: 11, fullName: "Ana Silva" };
const bruno = { id: 12, fullName: "Bruno Santos" };
const carlos = { id: 2, fullName: "Carlos Mendes" };
const rui = { id: 3, fullName: "Rui Alves" };
const sofia = { id: 4, fullName: "Sofia Lima" };

const project = {
  id: 7, editionId: 2, theme: "Smart campus occupancy monitor", summary: "Sensors and a dashboard that show how full each study room is.",
  state: "PROPOSED", members: [ana, bruno], supervisor: null, reviewComment: null,
  createdAt: "2026-11-07T10:00:00Z", updatedAt: "2026-11-07T10:00:00Z",
};

const submission = {
  id: 31, projectId: 7, milestoneId: 5, version: 2, submittedAt: "2027-02-27T18:10:00Z", submittedBy: ana,
  fileName: "milestone-1.pdf", fileSizeKb: 2, sizeBytes: 1536, contentType: "application/pdf",
  sha256: "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
  notes: "First version", status: "SUBMITTED", late: false, comments: [{ id: 1, author: carlos, at: "2027-03-05T11:00:00Z", text: "Please detail the data model." }],
};

const defence = { projectId: 7, startsAt: "2027-06-15T09:00:00Z", room: "Room C1", durationMin: 45, jury: [rui, sofia, { id: 1, fullName: "Marta Costa" }] };

/** JSON of the project, deliverable, defence, grading and minutes endpoints exactly as docs/api.md describes them. */
export const dtoWorkflow = {
  ana, bruno, carlos, rui, sofia,
  project,
  approved: { ...project, state: "SUPERVISOR_ASSIGNED", supervisor: carlos },
  rejected: { ...project, id: 3, state: "REJECTED", reviewComment: "Not feasible in a semester." },
  supervisedItem: { project: { ...project, state: "FINAL_SUBMITTED", supervisor: carlos }, awaitingReview: true, needsDefence: true },
  candidate: { id: 12, studentNumber: "000002", username: "bruno", fullName: "Bruno Santos", email: "bruno@students.example", active: true },
  event: { id: 1, projectId: 7, at: "2026-11-07T10:00:00Z", actor: ana, action: "Submitted proposal", fromState: null, toState: "PROPOSED", comment: null },
  submission,
  row: { milestone: dto.milestone, submission },
  emptyRow: { milestone: dto.milestoneFinal, submission: null },
  reviewItem: { project: { ...project, state: "IN_PROGRESS", supervisor: carlos }, milestone: dto.milestone, submission },
  defence,
  session: {
    projectId: 7,
    attendance: [{ person: ana, role: "STUDENT", present: true }, { person: rui, role: "JURY", present: true }],
    times: [{ party: "Group", plannedMin: 20, usedMin: 18 }],
    behaviour: [{ student: ana, note: "Clear and calm." }],
    closed: false,
  },
  sheet: {
    projectId: 7, projectTitle: "Smart campus occupancy monitor", projectState: "DEFENDED",
    criteria: [{ id: 8, editionId: 2, name: "Report", weight: 60, scaleMin: 0, scaleMax: 20 }, { id: 9, editionId: 2, name: "Defence", weight: 40, scaleMin: 0, scaleMax: 20 }],
    scale: { min: 0, max: 20 }, students: [ana, bruno],
    members: [
      { member: rui, submitted: false, scores: { "11": { "8": 15, "9": null }, "12": { "8": null, "9": null } } },
      { member: sofia, submitted: true, scores: null },
    ],
    callerId: 3, complete: false,
  },
  grades: [{ student: ana, memberGrades: [15.5, null, 14], finalGrade: 14.75 }, { student: bruno, memberGrades: [null, null, null], finalGrade: null }],
  minutes: {
    projectId: 7, projectState: "GRADED", projectTitle: "Smart campus occupancy monitor", course: "Project course", academicYear: "2026/2027",
    startsAt: defence.startsAt, room: "Room C1", durationMin: 45, supervisor: carlos, jury: defence.jury,
    students: [{ id: 11, fullName: "Ana Silva", studentNumber: "000001" }],
    attendance: [{ person: ana, role: "STUDENT", present: true }], times: [{ party: "Group", plannedMin: 20, usedMin: 18 }],
    behaviour: [{ student: ana, note: "Clear and calm." }],
    criteria: [{ criterionId: 8, name: "Report", weight: 60, scaleMin: 0, scaleMax: 20, averages: [{ student: ana, average: 15.33 }] }],
    finals: [{ student: ana, memberGrades: [15.5, 14.5, 14], finalGrade: 14.67 }], scaleMax: 20, official: true,
  },
};

/** JSON of the polish endpoints exactly as the contract describes them. */
export const dtoPolish = {
  myGrade: { studentId: 11, finalGrade: 16.25, scale: 20, closedAt: "2027-06-20T10:00:00Z" },
  professor: { id: 3, username: "rui", fullName: "Rui Alves", email: "rui@university.example", role: "PROFESSOR", admin: false, active: true, studentNumber: null, mustChangePassword: false },
  loginPage: {
    items: [
      { username: "marta", success: true, address: "10.0.0.12", at: "2027-05-20T08:12:00Z" },
      { username: "admin", success: false, address: "203.0.113.9", at: "2027-05-18T03:15:00Z" },
    ],
    page: 0, size: 20, totalElements: 2, totalPages: 1,
  },
};
