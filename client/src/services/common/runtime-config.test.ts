import { describe, expect, it } from "vitest";
import { defaultRuntimeConfig, mergeRuntimeConfig } from "@/services/common/runtime-config";

describe("runtime config", () => {
  it("defaults to mock data, same-origin API in development and the local server otherwise", () => {
    expect(defaultRuntimeConfig(true)).toEqual({ dataSource: "mock", apiBaseUrl: "", requestTimeoutMs: 15000 });
    expect(defaultRuntimeConfig(false).apiBaseUrl).toBe("http://localhost:8080");
  });

  it("lets later layers win and normalises the base URL", () => {
    const config = mergeRuntimeConfig(
      defaultRuntimeConfig(false),
      { dataSource: "api", apiBaseUrl: "https://staging.example.org///" },
      { apiBaseUrl: " https://prod.example.org/ " },
    );

    expect(config).toMatchObject({ dataSource: "api", apiBaseUrl: "https://prod.example.org" });
  });

  it("ignores invalid values", () => {
    const config = mergeRuntimeConfig(defaultRuntimeConfig(false), {
      dataSource: "sqlite",
      apiBaseUrl: 42,
      requestTimeoutMs: 5,
    });

    expect(config).toEqual(defaultRuntimeConfig(false));
  });

  it("accepts a valid timeout and skips missing layers", () => {
    const config = mergeRuntimeConfig(defaultRuntimeConfig(false), undefined, null, { requestTimeoutMs: 30000 });

    expect(config.requestTimeoutMs).toBe(30000);
  });
});
