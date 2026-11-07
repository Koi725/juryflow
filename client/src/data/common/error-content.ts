/** Friendly texts for the server's error codes (docs/api.md). Codes that are not listed show the server's own message. */
export const errorCodeMessages: Record<string, string> = {
  NETWORK: "The server cannot be reached. Check the connection and the server address, then try again.",
  FORBIDDEN: "You are not allowed to do this.",
  PASSWORD_CHANGE_REQUIRED: "You must choose a new password before you can continue.",
  MALFORMED_REQUEST: "The request could not be read. Reload the page and try again.",
  INVALID_PARAMETER: "Something in the request is missing or not valid.",
  ILLEGAL_TRANSITION: "The project is not in a state that allows this step. Reload to see where it is now.",
  ALREADY_IN_PROJECT: "One of the students already belongs to a project in this edition.",
  PROJECT_NOT_OPEN: "Deliverables can only be submitted once a supervisor is assigned and until the final one is in.",
  FINAL_DEADLINE_PASSED: "The deadline of the final submission has passed.",
  ALREADY_ACKNOWLEDGED: "The supervisor already acknowledged this deliverable, so it cannot be changed.",
  SUPERSEDED: "A newer version of this file was uploaded. Reload to see the current one.",
  NOT_SCHEDULABLE: "A defence can only be scheduled once the final deliverable is submitted.",
  JURY_DOUBLE_BOOKED: "A jury member has another defence at that time. Pick another time or another jury member.",
  SESSION_CLOSED: "The defence session is already closed.",
  DEFENCE_NOT_SCHEDULED: "No defence is scheduled for this project yet.",
  DEFENCE_NOT_HELD: "The defence did not take place yet.",
  GRADING_NOT_OPEN: "Grades can only be entered after the defence session is closed.",
  CRITERIA_INCOMPLETE: "The edition's grading criteria do not add up to 100. Ask an administrator to fix them.",
  ALREADY_SUBMITTED: "You already submitted your grades. They are locked.",
  MINUTES_NOT_AVAILABLE: "The minutes exist once the defence session took place.",
  CRITERIA_LOCKED: "A jury member already submitted grades in this edition, so its criteria can no longer be changed.",
  GRADE_NOT_AVAILABLE: "Your final grade is available after the project is closed.",
  EDITION_NOT_EMPTY: "This edition has students enrolled or projects, so it cannot be deleted. Remove them first.",
  SUPERVISOR_CHANGE_NOT_ALLOWED: "The supervisor can only be changed before the defence is scheduled.",
  LAST_ADMIN: "The last active administrator cannot be removed.",
  PAYLOAD_TOO_LARGE: "The file is too large.",
  INTERNAL_ERROR: "The server hit an unexpected problem. Try again; if it persists, tell an administrator.",
};

export function tooManyAttemptsMessage(retryAfterSeconds: number | null): string {
  if (retryAfterSeconds === null || retryAfterSeconds <= 0) return "Too many failed sign-in attempts. Wait a moment and try again.";
  if (retryAfterSeconds < 90) return `Too many failed sign-in attempts. Try again in ${retryAfterSeconds} seconds.`;
  const minutes = Math.ceil(retryAfterSeconds / 60);
  return `Too many failed sign-in attempts. Try again in ${minutes} minutes.`;
}
