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
import type { DownloadedFile, FieldErrors } from "@/types/common/common-types";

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
  code?: string;
  message?: string;
  fieldErrors?: { field: string; message: string }[];
};

/** Turns an API error response into the same errors the mock services throw. */
export function mapApiError(status: number, body: ApiErrorBody | null, retryAfter: string | null = null): ServiceError {
  const message = body?.message || `The server answered with status ${status}`;
  const code = body?.code;
  switch (status) {
    case 400: {
      const fieldErrors: FieldErrors = {};
      for (const violation of body?.fieldErrors ?? []) {
        fieldErrors[violation.field] ??= violation.message;
      }
      return new ValidationError(fieldErrors, message, code);
    }
    case 401:
      return new UnauthorizedError(message, code);
    case 403:
      return code === "PASSWORD_CHANGE_REQUIRED" ? new PasswordChangeRequiredError(message) : new ForbiddenError(message, code);
    case 404:
      return new NotFoundError(message, code);
    case 409:
      return new ConflictError(message, code);
    case 429: {
      const seconds = retryAfter === null ? Number.NaN : Number(retryAfter);
      return new TooManyAttemptsError(message, Number.isFinite(seconds) && seconds >= 0 ? Math.ceil(seconds) : null);
    }
    default:
      return new ServiceError(message, status, code);
  }
}

/** The file name of a Content-Disposition header (attachment; filename="x.pdf"). */
export function fileNameFrom(header: string | null): string | null {
  if (!header) return null;
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(header);
  if (encoded) {
    try {
      return decodeURIComponent(encoded[1]);
    } catch {
      /* fall through to the plain name */
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(header);
  return plain ? plain[1] : null;
}

/** The only place that calls fetch. Components never do. The token lives in memory only. */
export class HttpClient {
  private token: string | null = null;
  private readonly listeners = new Set<() => void>();
  private readonly passwordListeners = new Set<() => void>();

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

  /** Called when the server answers 403 PASSWORD_CHANGE_REQUIRED: the person must be sent to the password screen. */
  onPasswordChangeRequired(listener: () => void): () => void {
    this.passwordListeners.add(listener);
    return () => this.passwordListeners.delete(listener);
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
    await this.failIfNotOk(response, useToken);
    if (response.status === 204) return undefined as T;
    return (await this.readJson<T>(response)) as T;
  }

  /** Like get, but a 204 answers null (for example a project without a defence). */
  async getOrNull<T>(path: string): Promise<T | null> {
    const result = await this.request<T | undefined>("GET", path);
    return result === undefined ? null : result;
  }

  /** Downloads a file. The name comes from Content-Disposition when the server exposes it. */
  async download(path: string, fallbackName: string): Promise<DownloadedFile> {
    const useToken = this.token !== null;
    const headers: Record<string, string> = {};
    if (useToken) headers.Authorization = `Bearer ${this.token}`;
    const response = await this.send("GET", this.url(path), headers);
    await this.failIfNotOk(response, useToken);
    return { blob: await response.blob(), fileName: fileNameFrom(response.headers.get("Content-Disposition")) ?? fallbackName };
  }

  private async failIfNotOk(response: Response, useToken: boolean): Promise<void> {
    if (response.ok) return;
    const error = mapApiError(response.status, await this.readJson<ApiErrorBody>(response), response.headers.get("Retry-After"));
    if (response.status === 401 && useToken) {
      this.token = null;
      this.listeners.forEach((listener) => listener());
    }
    if (error instanceof PasswordChangeRequiredError) this.passwordListeners.forEach((listener) => listener());
    throw error;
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
