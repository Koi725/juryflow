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

export type FakeResponse = { status?: number; body?: unknown };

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
      : { status: 404, body: { status: 404, message: "Resource not found", fieldErrors: [] } };
    const status = result.status ?? 200;
    if (status === 204 || result.body === undefined) return new Response(null, { status: status === 200 ? 204 : status });
    return new Response(JSON.stringify(result.body), { status, headers: { "Content-Type": "application/json" } });
  });

  const client = new HttpClient({ baseUrl: "http://api.test", timeoutMs: 5000, fetchImpl: fetchImpl as unknown as typeof fetch });
  if (options.token) client.setToken(options.token);
  return { client, calls, last: () => calls[calls.length - 1] };
}

/** JSON exactly as the Spring Boot DTO records serialise. */
export const dto = {
  admin: { id: 1, username: "admin", fullName: "Administrator", email: "admin@juryflow.local", role: "PROFESSOR", admin: true, active: true, studentNumber: null },
  ana: { id: 11, username: "ana", fullName: "Ana Silva", email: "ana@students.example", role: "STUDENT", admin: false, active: true, studentNumber: "000001" },
  bruno: { id: 12, username: "bruno", fullName: "Bruno Santos", email: "bruno@students.example", role: "STUDENT", admin: false, active: false, studentNumber: "000002" },
  edition2027: { id: 2, courseId: 1, courseCode: "PROJ", courseName: "Project course", academicYear: "2026/2027" },
  edition2026: { id: 1, courseId: 1, courseCode: "PROJ", courseName: "Project course", academicYear: "2025/2026" },
  labEdition: { id: 3, courseId: 2, courseCode: "LAB", courseName: "Laboratory project", academicYear: "2026/2027" },
  milestone: { id: 5, editionId: 2, name: "Milestone 1", description: "First deliverable", deadline: "2027-03-01T23:59:00Z", position: 1 },
  criterion: { id: 8, editionId: 2, name: "Report", weight: 60, scaleMin: 0, scaleMax: 20, position: 1 },
  criterion2: { id: 9, editionId: 2, name: "Defence", weight: 40.5, scaleMin: 0, scaleMax: 20, position: 2 },
};
