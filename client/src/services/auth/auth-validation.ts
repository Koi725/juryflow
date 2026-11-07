import type { FieldErrors } from "@/types/common/common-types";
import type { LoginRequest } from "@/types/auth/auth-types";

export function validateLogin(request: LoginRequest): FieldErrors {
  const errors: FieldErrors = {};
  if (!request.username.trim()) errors.username = "Username is required";
  if (!request.password) errors.password = "Password is required";
  return errors;
}
