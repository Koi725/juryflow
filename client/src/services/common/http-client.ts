import {
  ConflictError,
  ForbiddenError,
  NetworkError,
  NotFoundError,
  ServiceError,
  UnauthorizedError,
  ValidationError,
} from "@/services/common/service-errors";
import type { FieldErrors } from "@/types/common/common-types";

export type QueryValue = string | number | boolean | null | undefined;

export type RequestOptions = {
  query?: Record<string, QueryValue>;
  /** JSON request body. */
  json?: unknown;
  /** Multipart request body (the browser sets the boundary). */
  form?: FormData;
  /** Set false for calls made without a session, such as login. */
  authenticated?: boolean;
};

export type HttpClientOptions = {
  baseUrl: string;
  timeoutMs: number;
  /** Injected in tests. */
  fetchImpl?: typeof fetch;
};

/** Shape of the server's error body (ApiError). */
type ApiErrorBody = {
  status?: number;
  message?: string;
  fieldErrors?: { field: string; message: string }[];
};

/** Turns an API error response into the same errors the mock services throw. */
export function mapApiError(status: number, body: ApiErrorBody | null): ServiceError {
  const message = body?.message || `The server answered with status ${status}`;
  switch (status) {
    case 400: {
      const fieldErrors: FieldErrors = {};
      for (const violation of body?.fieldErrors ?? []) {
        fieldErrors[violation.field] ??= violation.message;
      }
      return new ValidationError(fieldErrors, message);
    }
    case 401:
      return new UnauthorizedError(message);
    case 403:
      return new ForbiddenError(message);
    case 404:
      return new NotFoundError(message);
    case 409:
      return new ConflictError(message);
    default:
      return new ServiceError(message, status);
  }
}

/** The only place that calls fetch. Components never do. The token lives in memory only. */
export class HttpClient {
  private token: string | null = null;
  private readonly listeners = new Set<() => void>();

  constructor(private readonly options: HttpClientOptions) {}

  setToken(token: string | null): void {
    this.token = token;
  }

  hasToken(): boolean {
    return this.token !== null;
  }

  /** Called when an authenticated request is answered with 401 (the session is already cleared). */
  onUnauthorized(listener: () => void): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  get<T>(path: string, query?: Record<string, QueryValue>): Promise<T> {
    return this.request<T>("GET", path, { query });
  }

  post<T>(path: string, options?: RequestOptions): Promise<T> {
    return this.request<T>("POST", path, options);
  }

  put<T>(path: string, options?: RequestOptions): Promise<T> {
    return this.request<T>("PUT", path, options);
  }

  delete<T = void>(path: string): Promise<T> {
    return this.request<T>("DELETE", path);
  }

  async request<T>(method: string, path: string, options: RequestOptions = {}): Promise<T> {
    const headers: Record<string, string> = { Accept: "application/json" };
    const useToken = options.authenticated !== false && this.token !== null;
    if (useToken) headers.Authorization = `Bearer ${this.token}`;

    let body: BodyInit | undefined;
    if (options.form) {
      body = options.form;
    } else if (options.json !== undefined) {
      headers["Content-Type"] = "application/json";
      body = JSON.stringify(options.json);
    }

    const response = await this.send(method, this.url(path, options.query), headers, body);

    if (!response.ok) {
      const error = mapApiError(response.status, await this.readJson<ApiErrorBody>(response));
      if (response.status === 401 && useToken) {
        this.token = null;
        this.listeners.forEach((listener) => listener());
      }
      throw error;
    }
    if (response.status === 204) return undefined as T;
    return (await this.readJson<T>(response)) as T;
  }

  private url(path: string, query?: Record<string, QueryValue>): string {
    const params = new URLSearchParams();
    for (const [key, value] of Object.entries(query ?? {})) {
      if (value !== undefined && value !== null && value !== "") params.set(key, String(value));
    }
    const text = params.toString();
    return `${this.options.baseUrl}${path}${text ? `?${text}` : ""}`;
  }

  private async send(method: string, url: string, headers: Record<string, string>, body?: BodyInit): Promise<Response> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), this.options.timeoutMs);
    const doFetch = this.options.fetchImpl ?? globalThis.fetch.bind(globalThis);
    try {
      return await doFetch(url, { method, headers, body, signal: controller.signal });
    } catch (error) {
      if (controller.signal.aborted) throw new NetworkError("The server did not answer in time");
      throw new NetworkError(error instanceof Error ? `The server cannot be reached (${error.message})` : undefined);
    } finally {
      clearTimeout(timer);
    }
  }

  private async readJson<T>(response: Response): Promise<T | null> {
    try {
      return (await response.json()) as T;
    } catch {
      return null;
    }
  }
}
