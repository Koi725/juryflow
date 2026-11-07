import { isValidEmail, isValidUsername, MAX_PASSWORD_LENGTH, MIN_PASSWORD_LENGTH } from "@/services/student/student-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { NewProfessorInput, UserResponse } from "@/types/user/user-types";

/** Same rules as the backend's professor registration request. */
export function validateNewProfessor(input: NewProfessorInput, existing: UserResponse[]): FieldErrors {
  const errors: FieldErrors = {};

  const name = input.fullName.trim();
  if (name.length < 1 || name.length > 200) errors.fullName = "Full name is required (at most 200 characters)";
  if (!isValidEmail(input.email)) errors.email = "Enter a valid email address";

  if (!isValidUsername(input.username)) errors.username = "3 to 64 characters: letters, digits, . _ -";
  else if (existing.some((user) => user.username === input.username.trim())) errors.username = "Username already taken";

  if (input.password.length < MIN_PASSWORD_LENGTH || input.password.length > MAX_PASSWORD_LENGTH) {
    errors.password = `${MIN_PASSWORD_LENGTH} to ${MAX_PASSWORD_LENGTH} characters`;
  }
  return errors;
}
