import type { FieldErrors } from "@/types/common/common-types";
import type { ChangePasswordRequest, LoginRequest } from "@/types/auth/auth-types";

export function validateLogin(request: LoginRequest): FieldErrors {
  const errors: FieldErrors = {};
  if (!request.username.trim()) errors.username = "Username is required";
  if (!request.password) errors.password = "Password is required";
  return errors;
}

export function validateChangePassword(request: ChangePasswordRequest, confirmation: string): FieldErrors {
  const errors: FieldErrors = {};
  if (!request.currentPassword) errors.currentPassword = "Enter your current password";
  if (request.newPassword.length < 8 || request.newPassword.length > 72) errors.newPassword = "8 to 72 characters";
  else if (request.newPassword === request.currentPassword) errors.newPassword = "The new password must differ from the current one";
  if (confirmation !== request.newPassword) errors.confirmation = "The passwords do not match";
  return errors;
}
