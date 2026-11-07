export type DataSource = "mock" | "api";

export type RuntimeConfig = {
  /** "mock": everything in memory. "api": the features the server already has use the real API. */
  dataSource: DataSource;
  /** Server origin without a trailing slash. An empty string means "same origin" (dev proxy). */
  apiBaseUrl: string;
  requestTimeoutMs: number;
};

export const DEFAULT_TIMEOUT_MS = 15_000;

/** Overrides that can come from a JSON file, the Electron preload or build-time environment variables. */
export type RawRuntimeConfig = Partial<Record<"dataSource" | "apiBaseUrl" | "requestTimeoutMs", unknown>>;

function asDataSource(value: unknown, fallback: DataSource): DataSource {
  return value === "mock" || value === "api" ? value : fallback;
}

function asBaseUrl(value: unknown, fallback: string): string {
  if (typeof value !== "string") return fallback;
  return value.trim().replace(/\/+$/, "");
}

function asTimeout(value: unknown, fallback: number): number {
  return typeof value === "number" && Number.isFinite(value) && value >= 1000 ? value : fallback;
}

/** Merges layers of configuration; later layers win, invalid values are ignored. */
export function mergeRuntimeConfig(defaults: RuntimeConfig, ...layers: (RawRuntimeConfig | null | undefined)[]): RuntimeConfig {
  return layers.reduce<RuntimeConfig>(
    (config, layer) =>
      layer
        ? {
            dataSource: asDataSource(layer.dataSource, config.dataSource),
            apiBaseUrl: asBaseUrl(layer.apiBaseUrl, config.apiBaseUrl),
            requestTimeoutMs: asTimeout(layer.requestTimeoutMs, config.requestTimeoutMs),
          }
        : config,
    defaults,
  );
}

/**
 * Defaults: mock data. In `next dev` the API base URL is empty so requests go to the same origin,
 * where Next proxies /api to the local server. In a build it is the local server.
 */
export function defaultRuntimeConfig(isDevelopment: boolean): RuntimeConfig {
  return { dataSource: "mock", apiBaseUrl: isDevelopment ? "" : "http://localhost:8080", requestTimeoutMs: DEFAULT_TIMEOUT_MS };
}

/**
 * Resolution order (later wins): defaults, build-time NEXT_PUBLIC_* variables, then the config injected by the
 * Electron preload (read from a JSON file next to the executable or in the user data folder).
 */
export function resolveRuntimeConfig(): RuntimeConfig {
  const fromEnv: RawRuntimeConfig = {
    dataSource: process.env.NEXT_PUBLIC_DATA_SOURCE,
    apiBaseUrl: process.env.NEXT_PUBLIC_API_URL,
  };
  const injected = typeof window !== "undefined" ? (window.juryflow?.config as RawRuntimeConfig | undefined) : undefined;
  return mergeRuntimeConfig(defaultRuntimeConfig(process.env.NODE_ENV !== "production"), fromEnv, injected);
}
