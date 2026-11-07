import type { FieldErrors } from "@/types/common/common-types";
import type { RegisterStudentInput, Student } from "@/types/student/student-types";

const STUDENT_NUMBER = /^\d{5,9}$/;
const USERNAME = /^[a-z0-9._-]{3,64}$/;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
export const MIN_PASSWORD_LENGTH = 8;

export function isValidEmail(value: string): boolean {
  return EMAIL.test(value.trim());
}

export function isValidStudentNumber(value: string): boolean {
  return STUDENT_NUMBER.test(value.trim());
}

export function isValidUsername(value: string): boolean {
  return USERNAME.test(value.trim());
}

export function validateRegistration(input: RegisterStudentInput, existing: Student[]): FieldErrors {
  const errors: FieldErrors = {};

  if (!isValidStudentNumber(input.studentNumber)) errors.studentNumber = "Use 5 to 9 digits";
  else if (existing.some((s) => s.studentNumber === input.studentNumber.trim())) errors.studentNumber = "Number already registered";

  const name = input.fullName.trim();
  if (name.length < 3 || name.length > 200) errors.fullName = "Full name must have 3 to 200 characters";

  if (!isValidEmail(input.email)) errors.email = "Enter a valid email address";

  if (!isValidUsername(input.username)) errors.username = "3 to 64 characters: lowercase letters, digits, . _ -";
  else if (existing.some((s) => s.username === input.username.trim())) errors.username = "Username already taken";

  if (input.password.length < MIN_PASSWORD_LENGTH) errors.password = `At least ${MIN_PASSWORD_LENGTH} characters`;

  return errors;
}
