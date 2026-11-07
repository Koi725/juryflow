import type { FieldErrors } from "@/types/common/common-types";
import type { RegisterStudentInput, Student } from "@/types/student/student-types";

/** Same rules as the backend RegisterStudentRequest and the Excel import. */
const STUDENT_NUMBER = /^[A-Za-z0-9]{1,32}$/;
const USERNAME = /^[A-Za-z0-9._-]{3,64}$/;
const EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;
export const MIN_PASSWORD_LENGTH = 8;
export const MAX_PASSWORD_LENGTH = 72; // BCrypt input limit

export function isValidEmail(value: string): boolean {
  const email = value.trim();
  return email.length <= 255 && EMAIL.test(email);
}

export function isValidStudentNumber(value: string): boolean {
  return STUDENT_NUMBER.test(value.trim());
}

export function isValidUsername(value: string): boolean {
  return USERNAME.test(value.trim());
}

export function validateRegistration(input: RegisterStudentInput, existing: Student[]): FieldErrors {
  const errors: FieldErrors = {};

  if (!isValidStudentNumber(input.studentNumber)) errors.studentNumber = "Up to 32 letters or digits";
  else if (existing.some((s) => s.studentNumber === input.studentNumber.trim())) errors.studentNumber = "Number already registered";

  const name = input.fullName.trim();
  if (name.length < 1 || name.length > 200) errors.fullName = "Full name is required (at most 200 characters)";

  if (!isValidEmail(input.email)) errors.email = "Enter a valid email address";

  if (!isValidUsername(input.username)) errors.username = "3 to 64 characters: letters, digits, . _ -";
  else if (existing.some((s) => s.username === input.username.trim())) errors.username = "Username already taken";

  if (input.password.length < MIN_PASSWORD_LENGTH || input.password.length > MAX_PASSWORD_LENGTH) {
    errors.password = `${MIN_PASSWORD_LENGTH} to ${MAX_PASSWORD_LENGTH} characters`;
  }

  return errors;
}
