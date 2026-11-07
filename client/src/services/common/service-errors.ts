import type { FieldErrors } from "@/types/common/common-types";

/** Errors raised by services. They mirror the HTTP statuses the backend will answer with. */
export class ServiceError extends Error {
  readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = new.target.name;
    this.status = status;
  }
}

export class ValidationError extends ServiceError {
  readonly fieldErrors: FieldErrors;

  constructor(fieldErrors: FieldErrors, message = "Validation failed") {
    super(message, 400);
    this.fieldErrors = fieldErrors;
  }
}

export class UnauthorizedError extends ServiceError {
  constructor(message = "Authentication required") {
    super(message, 401);
  }
}

export class ForbiddenError extends ServiceError {
  constructor(message = "Access denied") {
    super(message, 403);
  }
}

export class NotFoundError extends ServiceError {
  constructor(message = "Resource not found") {
    super(message, 404);
  }
}

/** The request is valid but not allowed in the current state (workflow, deadline). */
export class ConflictError extends ServiceError {
  constructor(message: string) {
    super(message, 409);
  }
}

/** The server could not be reached, or did not answer in time. There is no HTTP status, so it is 0. */
export class NetworkError extends ServiceError {
  constructor(message = "The server cannot be reached") {
    super(message, 0);
  }
}

export function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Unexpected error";
}

/** The field errors of a validation failure, or null when there are none to show next to inputs. */
export function fieldErrorsOf(error: unknown): FieldErrors | null {
  return error instanceof ValidationError && Object.keys(error.fieldErrors).length > 0 ? error.fieldErrors : null;
}
