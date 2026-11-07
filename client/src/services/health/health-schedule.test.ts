import { describe, expect, it } from "vitest";
import { FIRST_RETRY_MS, HEALTHY_INTERVAL_MS, MAX_RETRY_MS, nextCheckDelay } from "@/services/health/health-schedule";

describe("nextCheckDelay", () => {
  it("checks every 30 seconds while the server answers", () => {
    expect(nextCheckDelay(0)).toBe(HEALTHY_INTERVAL_MS);
  });

  it("backs off while the server fails, up to a ceiling", () => {
    expect([1, 2, 3, 4, 5].map(nextCheckDelay)).toEqual([5000, 10000, 20000, 40000, 80000]);
    expect(nextCheckDelay(6)).toBe(MAX_RETRY_MS);
    expect(nextCheckDelay(50)).toBe(MAX_RETRY_MS);
    expect(nextCheckDelay(1)).toBe(FIRST_RETRY_MS);
  });
});
