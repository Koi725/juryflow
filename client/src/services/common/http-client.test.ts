import { afterEach, describe, expect, it, vi } from "vitest";
import { HttpClient, fileNameFrom } from "@/services/common/http-client";
import {
  ConflictError,
  ForbiddenError,
  NetworkError,
  NotFoundError,
  PasswordChangeRequiredError,
  ServiceError,
  TooManyAttemptsError,
  UnauthorizedError,
  ValidationError,
} from "@/services/common/service-errors";

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function setup(response: Response | (() => Promise<Response>), timeoutMs = 5000, baseUrl = "http://api.test") {
  const fetchImpl = vi.fn(typeof response === "function" ? response : async () => response.clone());
  const client = new HttpClient({ baseUrl, timeoutMs, fetchImpl: fetchImpl as unknown as typeof fetch });
  return { client, fetchImpl };
}

const lastCall = (fetchImpl: ReturnType<typeof vi.fn>) => {
  const [url, init] = fetchImpl.mock.calls.at(-1) as [string, RequestInit];
  return { url, init, headers: init.headers as Record<string, string> };
};

/** Awaits a promise that must reject and returns the error with its useful fields typed. */
async function failureOf(promise: Promise<unknown>): Promise<ServiceError & { fieldErrors: Record<string, string> }> {
  try {
    await promise;
  } catch (error) {
    return error as ServiceError & { fieldErrors: Record<string, string> };
  }
  throw new Error("The call was expected to fail");
}

afterEach(() => vi.useRealTimers());

describe("HttpClient requests", () => {
  it("builds the URL with query parameters and skips empty ones", async () => {
    const { client, fetchImpl } = setup(json(200, { items: [] }));

    await client.get("/api/users", { role: "STUDENT", q: "", active: undefined, page: 0, size: 20 });

    expect(lastCall(fetchImpl).url).toBe("http://api.test/api/users?role=STUDENT&page=0&size=20");
    expect(lastCall(fetchImpl).init.method).toBe("GET");
  });

  it("works with an empty base URL (dev proxy, same origin)", async () => {
    const { client, fetchImpl } = setup(json(200, {}), 5000, "");

    await client.get("/api/me");

    expect(lastCall(fetchImpl).url).toBe("/api/me");
  });

  it("sends the bearer token once it is set, and not after it is cleared", async () => {
    const { client, fetchImpl } = setup(json(200, {}));

    await client.get("/api/me");
    expect(lastCall(fetchImpl).headers.Authorization).toBeUndefined();

    client.setToken("abc");
    await client.get("/api/me");
    expect(lastCall(fetchImpl).headers.Authorization).toBe("Bearer abc");

    client.setToken(null);
    await client.get("/api/me");
    expect(lastCall(fetchImpl).headers.Authorization).toBeUndefined();
  });

  it("does not send the token when a call is marked unauthenticated", async () => {
    const { client, fetchImpl } = setup(json(200, {}));
    client.setToken("abc");

    await client.post("/api/auth/login", { json: { username: "a", password: "b" }, authenticated: false });

    expect(lastCall(fetchImpl).headers.Authorization).toBeUndefined();
  });

  it("serialises a JSON body with the content type", async () => {
    const { client, fetchImpl } = setup(json(201, { id: 1 }));

    const result = await client.post<{ id: number }>("/api/courses", { json: { code: "PROJ", name: "Project" } });

    expect(result).toEqual({ id: 1 });
    expect(lastCall(fetchImpl).headers["Content-Type"]).toBe("application/json");
    expect(lastCall(fetchImpl).init.body).toBe('{"code":"PROJ","name":"Project"}');
  });

  it("sends multipart bodies without forcing a content type", async () => {
    const { client, fetchImpl } = setup(json(200, { ok: true }));
    const form = new FormData();
    form.append("file", new Blob(["x"]), "students.xlsx");

    await client.post("/api/editions/1/students/import", { form });

    const { init, headers } = lastCall(fetchImpl);
    expect(init.body).toBe(form);
    expect(headers["Content-Type"]).toBeUndefined();
  });

  it("returns undefined for 204 responses", async () => {
    const { client } = setup(new Response(null, { status: 204 }));

    await expect(client.delete("/api/editions/1/milestones/2")).resolves.toBeUndefined();
  });
});

describe("HttpClient errors", () => {
  it("maps 400 with field violations to a ValidationError", async () => {
    const { client } = setup(
      json(400, {
        status: 400,
        message: "Validation failed",
        fieldErrors: [
          { field: "username", message: "size must be between 3 and 64" },
          { field: "username", message: "second message is ignored" },
          { field: "email", message: "must be a well-formed email address" },
        ],
      }),
    );

    const failure = await failureOf(client.post("/api/users/students", { json: {} }));

    expect(failure).toBeInstanceOf(ValidationError);
    expect(failure.status).toBe(400);
    expect(failure.message).toBe("Validation failed");
    expect(failure.fieldErrors).toEqual({ username: "size must be between 3 and 64", email: "must be a well-formed email address" });
  });

  it("keeps the message of a plain 400 (no field errors)", async () => {
    const { client } = setup(json(400, { status: 400, message: "You cannot deactivate your own account", fieldErrors: [] }));

    const failure = await failureOf(client.post("/api/users/1/deactivate"));

    expect(failure).toBeInstanceOf(ValidationError);
    expect(failure.message).toBe("You cannot deactivate your own account");
    expect(failure.fieldErrors).toEqual({});
  });

  it.each([
    [403, ForbiddenError, "Access denied"],
    [404, NotFoundError, "Edition not found"],
    [409, ConflictError, "Course code 'PROJ' already exists"],
  ])("maps %i to the matching error with the server message", async (status, errorClass, message) => {
    const { client } = setup(json(status, { status, message, fieldErrors: [] }));

    const failure = await failureOf(client.get("/api/x"));

    expect(failure).toBeInstanceOf(errorClass);
    expect(failure.status).toBe(status);
    expect(failure.message).toBe(message);
  });

  it("maps other statuses to a ServiceError with that status", async () => {
    const { client } = setup(json(413, { status: 413, message: "Uploaded file is too large", fieldErrors: [] }));

    const failure = await failureOf(client.get("/api/x"));

    expect(failure).toBeInstanceOf(ServiceError);
    expect(failure.status).toBe(413);
    expect(failure.message).toBe("Uploaded file is too large");
  });

  it("falls back to a generic message when the error body is not JSON", async () => {
    const { client } = setup(new Response("<html>Bad gateway</html>", { status: 502 }));

    const failure = await failureOf(client.get("/api/x"));

    expect(failure.status).toBe(502);
    expect(failure.message).toMatch(/status 502/);
  });

  it("on 401 with a session: clears the token and notifies listeners", async () => {
    const { client, fetchImpl } = setup(json(401, { status: 401, message: "Authentication required", fieldErrors: [] }));
    const listener = vi.fn();
    client.onUnauthorized(listener);
    client.setToken("expired");

    const failure = await failureOf(client.get("/api/me"));

    expect(failure).toBeInstanceOf(UnauthorizedError);
    expect(client.hasToken()).toBe(false);
    expect(listener).toHaveBeenCalledOnce();
    await client.get("/api/me").catch(() => undefined);
    expect(lastCall(fetchImpl).headers.Authorization).toBeUndefined();
  });

  it("on 401 without a session (wrong login): throws but does not fire the session listener", async () => {
    const { client } = setup(json(401, { status: 401, message: "Invalid username or password", fieldErrors: [] }));
    const listener = vi.fn();
    client.onUnauthorized(listener);

    const failure = await failureOf(client.post("/api/auth/login", { json: {}, authenticated: false }));

    expect(failure).toBeInstanceOf(UnauthorizedError);
    expect(failure.message).toBe("Invalid username or password");
    expect(listener).not.toHaveBeenCalled();
  });

  it("stops notifying a listener after it unsubscribes", async () => {
    const { client } = setup(json(401, { status: 401, message: "x", fieldErrors: [] }));
    const listener = vi.fn();
    const off = client.onUnauthorized(listener);
    off();
    client.setToken("t");

    await client.get("/api/me").catch(() => undefined);

    expect(listener).not.toHaveBeenCalled();
  });

  it("turns a failed fetch into a NetworkError with status 0", async () => {
    const { client } = setup(async () => {
      throw new TypeError("Failed to fetch");
    });

    const failure = await failureOf(client.get("/api/me"));

    expect(failure).toBeInstanceOf(NetworkError);
    expect(failure.status).toBe(0);
    expect(failure.message).toMatch(/cannot be reached/);
  });

  it("aborts after the timeout and reports it", async () => {
    vi.useFakeTimers();
    const { client } = setup(
      () => new Promise<Response>(() => undefined), // never answers
      3000,
    );
    // make the injected fetch honour the abort signal like the real one
    const hanging = new HttpClient({
      baseUrl: "http://api.test",
      timeoutMs: 3000,
      fetchImpl: ((_url: string, init: RequestInit) =>
        new Promise((_resolve, reject) => {
          init.signal?.addEventListener("abort", () => reject(new DOMException("Aborted", "AbortError")));
        })) as unknown as typeof fetch,
    });

    const pending = failureOf(hanging.get("/api/me"));
    await vi.advanceTimersByTimeAsync(3001);

    const failure = await pending;
    expect(failure).toBeInstanceOf(NetworkError);
    expect(failure.message).toBe("The server did not answer in time");
    expect(client).toBeDefined();
  });

  it("keeps the error code of every error", async () => {
    const { client } = setup(json(409, { status: 409, code: "ILLEGAL_TRANSITION", message: "A project in state PROPOSED cannot move to APPROVED", fieldErrors: [] }));

    const failure = await failureOf(client.post("/api/projects/7/decision"));

    expect(failure).toBeInstanceOf(ConflictError);
    expect(failure.code).toBe("ILLEGAL_TRANSITION");
  });

  it("maps 429 to TooManyAttemptsError with the Retry-After seconds", async () => {
    const response = new Response(JSON.stringify({ status: 429, code: "TOO_MANY_ATTEMPTS", message: "Too many failed sign-in attempts", fieldErrors: [] }), {
      status: 429,
      headers: { "Content-Type": "application/json", "Retry-After": "120" },
    });
    const { client } = setup(response);

    const failure = await failureOf(client.post("/api/auth/login", { authenticated: false }));

    expect(failure).toBeInstanceOf(TooManyAttemptsError);
    expect((failure as unknown as TooManyAttemptsError).retryAfterSeconds).toBe(120);
    expect(failure.code).toBe("TOO_MANY_ATTEMPTS");
  });

  it("copes with a 429 that has no usable Retry-After", async () => {
    const { client } = setup(json(429, { status: 429, code: "TOO_MANY_ATTEMPTS", message: "Slow down", fieldErrors: [] }));

    expect(((await failureOf(client.get("/api/me"))) as unknown as TooManyAttemptsError).retryAfterSeconds).toBeNull();
  });

  it("tells the app when the server requires a password change, and keeps the session", async () => {
    const { client } = setup(json(403, { status: 403, code: "PASSWORD_CHANGE_REQUIRED", message: "Change your password first", fieldErrors: [] }));
    client.setToken("t0ken");
    const listener = vi.fn();
    client.onPasswordChangeRequired(listener);

    const failure = await failureOf(client.get("/api/projects/mine"));

    expect(failure).toBeInstanceOf(PasswordChangeRequiredError);
    expect(failure).toBeInstanceOf(ForbiddenError);
    expect(listener).toHaveBeenCalledTimes(1);
    expect(client.hasToken()).toBe(true);
  });

  it("does not treat an ordinary 403 as a password change", async () => {
    const { client } = setup(json(403, { status: 403, code: "FORBIDDEN", message: "Access denied", fieldErrors: [] }));
    const listener = vi.fn();
    client.onPasswordChangeRequired(listener);

    await failureOf(client.get("/api/users"));

    expect(listener).not.toHaveBeenCalled();
  });

  it("answers null for a 204 with getOrNull", async () => {
    const { client } = setup(new Response(null, { status: 204 }));

    expect(await client.getOrNull("/api/projects/7/defence")).toBeNull();
  });

  it("downloads a file, sends the token, and takes the name from Content-Disposition", async () => {
    const { client, fetchImpl } = setup(new Response("%PDF-1.4", { status: 200, headers: { "Content-Type": "application/pdf", "Content-Disposition": 'attachment; filename="minutes-7.pdf"' } }));
    client.setToken("t0ken");

    const file = await client.download("/api/projects/7/minutes.pdf", "fallback.pdf");

    expect(file.fileName).toBe("minutes-7.pdf");
    expect(await file.blob.text()).toBe("%PDF-1.4");
    expect(lastCall(fetchImpl).headers.Authorization).toBe("Bearer t0ken");
  });

  it("uses the fallback name when the header is missing, and maps download errors", async () => {
    const ok = setup(new Response("zip", { status: 200 }));
    expect((await ok.client.download("/api/deliverables/1/download", "deliverable-1")).fileName).toBe("deliverable-1");

    const missing = setup(json(404, { status: 404, code: "NOT_FOUND", message: "Deliverable not found", fieldErrors: [] }));
    expect(await failureOf(missing.client.download("/api/deliverables/9/download", "x"))).toBeInstanceOf(NotFoundError);
  });
});

describe("fileNameFrom", () => {
  it("reads quoted, bare and UTF-8 names", () => {
    expect(fileNameFrom('attachment; filename="report v2.pdf"')).toBe("report v2.pdf");
    expect(fileNameFrom("attachment; filename=report.pdf")).toBe("report.pdf");
    expect(fileNameFrom("attachment; filename*=UTF-8''relat%C3%B3rio.pdf")).toBe("relatório.pdf");
    expect(fileNameFrom(null)).toBeNull();
  });
});
