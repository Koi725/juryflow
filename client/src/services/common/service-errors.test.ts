import { describe, expect, it } from "vitest";
import {
  ConflictError,
  NetworkError,
  PasswordChangeRequiredError,
  ServiceError,
  TooManyAttemptsError,
  UnauthorizedError,
  ValidationError,
  errorMessage,
  fieldErrorsOf,
} from "@/services/common/service-errors";

describe("errorMessage", () => {
  it("shows a friendly text for known conflict codes", () => {
    expect(errorMessage(new ConflictError("A project in state PROPOSED cannot move to APPROVED", "ILLEGAL_TRANSITION"))).toMatch(/not in a state that allows this step/);
    expect(errorMessage(new ConflictError("raw", "JURY_DOUBLE_BOOKED"))).toMatch(/another defence at that time/);
    expect(errorMessage(new ConflictError("raw", "FINAL_DEADLINE_PASSED"))).toMatch(/deadline of the final submission has passed/);
  });

  it("keeps the server's message when the code has no friendly text (duplicates, validation, wrong password)", () => {
    expect(errorMessage(new ConflictError("Course code 'PROJ' already exists"))).toBe("Course code 'PROJ' already exists");
    expect(errorMessage(new UnauthorizedError("Invalid username or password"))).toBe("Invalid username or password");
    expect(errorMessage(new ServiceError("The current password is wrong", 400, "BAD_REQUEST"))).toBe("The current password is wrong");
  });

  it("explains a lockout with the Retry-After seconds", () => {
    expect(errorMessage(new TooManyAttemptsError("x", 45))).toBe("Too many failed sign-in attempts. Try again in 45 seconds.");
    expect(errorMessage(new TooManyAttemptsError("x", 600))).toBe("Too many failed sign-in attempts. Try again in 10 minutes.");
    expect(errorMessage(new TooManyAttemptsError("x", null))).toMatch(/Wait a moment/);
  });

  it("explains an unreachable server and a pending password change", () => {
    expect(errorMessage(new NetworkError())).toMatch(/cannot be reached/);
    expect(errorMessage(new PasswordChangeRequiredError())).toMatch(/new password/);
  });

  it("handles things that are not errors", () => {
    expect(errorMessage("boom")).toBe("Unexpected error");
  });
});

describe("fieldErrorsOf", () => {
  it("returns field errors only when there are some", () => {
    expect(fieldErrorsOf(new ValidationError({ theme: "too short" }))).toEqual({ theme: "too short" });
    expect(fieldErrorsOf(new ValidationError({}))).toBeNull();
    expect(fieldErrorsOf(new ConflictError("x"))).toBeNull();
  });
});
