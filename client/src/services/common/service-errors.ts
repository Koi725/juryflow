import { errorCodeMessages, tooManyAttemptsMessage } from "@/data/common/error-content";
import type { FieldErrors } from "@/types/common/common-types";

/** Errors raised by services. They mirror the HTTP statuses the backend will answer with. */
export class ServiceError extends Error {
  readonly status: number;
  /** The server's machine-readable error code (for example ILLEGAL_TRANSITION); absent for errors that never reached the server. */
  readonly code: string | undefined;

  constructor(message: string, status: number, code?: string) {
    super(message);
    this.name = new.target.name;
    this.status = status;
    this.code = code;
  }
}

export class ValidationError extends ServiceError {
  readonly fieldErrors: FieldErrors;

  constructor(fieldErrors: FieldErrors, message = "Validation failed", code = "VALIDATION_FAILED") {
    super(message, 400, code);
    this.fieldErrors = fieldErrors;
  }
}

export class UnauthorizedError extends ServiceError {
  constructor(message = "Authentication required", code = "UNAUTHORIZED") {
    super(message, 401, code);
  }
}

export class ForbiddenError extends ServiceError {
  constructor(message = "Access denied", code = "FORBIDDEN") {
    super(message, 403, code);
  }
}

/** The account must change its password first; every other endpoint answers 403 until it did. */
export class PasswordChangeRequiredError extends ForbiddenError {
  constructor(message = "The password must be changed first") {
    super(message, "PASSWORD_CHANGE_REQUIRED");
  }
}

export class NotFoundError extends ServiceError {
  constructor(message = "Resource not found", code = "NOT_FOUND") {
    super(message, 404, code);
  }
}

/** The request is valid but not allowed in the current state (workflow, deadline). */
export class ConflictError extends ServiceError {
  constructor(message: string, code = "CONFLICT") {
    super(message, 409, code);
  }
}

/** Too many failed logins (429). `retryAfterSeconds` comes from the Retry-After header. */
export class TooManyAttemptsError extends ServiceError {
  readonly retryAfterSeconds: number | null;

  constructor(message: string, retryAfterSeconds: number | null) {
    super(message, 429, "TOO_MANY_ATTEMPTS");
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

/** The server could not be reached, or did not answer in time. There is no HTTP status, so it is 0. */
export class NetworkError extends ServiceError {
  constructor(message = "The server cannot be reached") {
    super(message, 0);
  }
}

/** The message to show a person: a friendly text for known error codes, otherwise the error's own message. */
export function errorMessage(error: unknown): string {
  if (!(error instanceof Error)) return "Unexpected error";
  if (error instanceof TooManyAttemptsError) return tooManyAttemptsMessage(error.retryAfterSeconds);
  if (error instanceof ServiceError && error.code) {
    const friendly = errorCodeMessages[error.code];
    if (friendly) return friendly;
  }
  if (error instanceof NetworkError) return errorCodeMessages.NETWORK;
  return error.message;
}

/** The field errors of a validation failure, or null when there are none to show next to inputs. */
export function fieldErrorsOf(error: unknown): FieldErrors | null {
  return error instanceof ValidationError && Object.keys(error.fieldErrors).length > 0 ? error.fieldErrors : null;
}
