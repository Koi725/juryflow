import type { FieldErrors } from "@/types/common/common-types";
import type { SubmitDeliverableInput } from "@/types/deliverable/deliverable-types";

export const MAX_FILE_KB = 25 * 1024;
export const ALLOWED_EXTENSIONS = [".pdf", ".zip"];
export const NOTES_MAX = 500;
export const COMMENT_MIN = 3;
export const COMMENT_MAX = 1000;

export function validateSubmission(input: Pick<SubmitDeliverableInput, "fileName" | "fileSizeKb" | "notes">): FieldErrors {
  const errors: FieldErrors = {};
  const name = input.fileName.trim().toLowerCase();

  if (!name) errors.file = "Choose a file to submit";
  else if (!ALLOWED_EXTENSIONS.some((ext) => name.endsWith(ext))) errors.file = `Only ${ALLOWED_EXTENSIONS.join(" or ")} files are accepted`;
  else if (input.fileSizeKb > MAX_FILE_KB) errors.file = "The file is larger than 25 MB";
  else if (input.fileSizeKb <= 0) errors.file = "The file is empty";

  if (input.notes.length > NOTES_MAX) errors.notes = `At most ${NOTES_MAX} characters`;
  return errors;
}

export function validateComment(text: string): FieldErrors {
  const length = text.trim().length;
  return length < COMMENT_MIN || length > COMMENT_MAX ? { comment: `Write ${COMMENT_MIN} to ${COMMENT_MAX} characters` } : {};
}
