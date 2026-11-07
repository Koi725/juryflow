import { ValidationError } from "@/services/common/service-errors";
import type { FieldErrors } from "@/types/common/common-types";

/** Renames the server's field names to the keys the forms use (for example memberIds -> members). */
export function renameFields(fieldErrors: FieldErrors, names: Record<string, string>): FieldErrors {
  const renamed: FieldErrors = {};
  for (const [field, message] of Object.entries(fieldErrors)) renamed[names[field] ?? field] ??= message;
  return renamed;
}

/** Runs a call and gives its validation errors the form's field names. */
export async function withFieldNames<T>(names: Record<string, string>, call: () => Promise<T>): Promise<T> {
  try {
    return await call();
  } catch (error) {
    if (error instanceof ValidationError) {
      throw new ValidationError(renameFields(error.fieldErrors, names), error.message, error.code);
    }
    throw error;
  }
}
