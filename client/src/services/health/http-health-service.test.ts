import { describe, expect, it } from "vitest";
import { HttpHealthService } from "@/services/health/http-health-service";
import { fakeApi } from "@/test-utils/fake-api";

describe("HttpHealthService", () => {
  it("is up when the server and its database answer, without sending a token", async () => {
    const api = fakeApi({ "GET /api/health": () => ({ body: { status: "UP", database: "UP" } }) }, { token: "t0ken" });

    expect(await new HttpHealthService(api.client).isUp()).toBe(true);
    expect(api.last().headers.Authorization).toBeUndefined();
  });

  it("is down on 503 when the database does not answer", async () => {
    const api = fakeApi({ "GET /api/health": () => ({ status: 503, body: { status: "DOWN", database: "DOWN" } }) });

    expect(await new HttpHealthService(api.client).isUp()).toBe(false);
  });

  it("is down when the server cannot be reached, and never throws", async () => {
    const { HttpClient } = await import("@/services/common/http-client");
    const client = new HttpClient({ baseUrl: "http://api.test", timeoutMs: 1000, fetchImpl: (async () => { throw new TypeError("fetch failed"); }) as unknown as typeof fetch });

    expect(await new HttpHealthService(client).isUp()).toBe(false);
  });

  it("is down when the body says so even with a 200", async () => {
    const api = fakeApi({ "GET /api/health": () => ({ body: { status: "UP", database: "DOWN" } }) });

    expect(await new HttpHealthService(api.client).isUp()).toBe(false);
  });
});
