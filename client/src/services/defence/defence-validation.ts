import type { FieldErrors } from "@/types/common/common-types";
import type { ScheduleDefenceInput, SessionRecord } from "@/types/defence/defence-types";

export const JURY_SIZE = 3;
export const DURATION_MIN = 15;
export const DURATION_MAX = 180;
export const MAX_MINUTES_PER_PARTY = 600;
export const NOTE_MAX = 1000;

const DATE = /^\d{4}-\d{2}-\d{2}$/;
const TIME = /^([01]\d|2[0-3]):[0-5]\d$/;

/** Builds the ISO instant of a schedule form. Date and time are entered and shown in UTC in the mock. */
export function toInstant(date: string, time: string): string | null {
  if (!DATE.test(date) || !TIME.test(time)) return null;
  const parsed = new Date(`${date}T${time}:00Z`);
  return Number.isNaN(parsed.getTime()) ? null : parsed.toISOString();
}

export function overlaps(aStart: string, aDurationMin: number, bStart: string, bDurationMin: number): boolean {
  const aFrom = new Date(aStart).getTime();
  const bFrom = new Date(bStart).getTime();
  return aFrom < bFrom + bDurationMin * 60_000 && bFrom < aFrom + aDurationMin * 60_000;
}

export function validateSchedule(input: ScheduleDefenceInput, now: Date): FieldErrors {
  const errors: FieldErrors = {};
  const instant = toInstant(input.date, input.time);

  if (!input.date) errors.date = "Choose the date";
  else if (!instant) errors.date = "Enter a valid date and time";
  else if (new Date(instant).getTime() < now.getTime()) errors.date = "The defence must be in the future";

  if (!input.time) errors.time = "Choose the start time";
  else if (!TIME.test(input.time)) errors.time = "Enter a valid time";

  const room = input.room.trim();
  if (room.length < 2 || room.length > 60) errors.room = "Room must have 2 to 60 characters";

  if (!Number.isInteger(input.durationMin) || input.durationMin < DURATION_MIN || input.durationMin > DURATION_MAX) {
    errors.durationMin = `Duration must be ${DURATION_MIN} to ${DURATION_MAX} minutes`;
  }

  const unique = new Set(input.juryIds.filter(Boolean));
  if (input.juryIds.length !== JURY_SIZE || input.juryIds.some((id) => !id)) errors.jury = `Choose ${JURY_SIZE} jury members`;
  else if (unique.size !== JURY_SIZE) errors.jury = "A professor can sit only once on the jury";
  return errors;
}

export function validateSession(record: SessionRecord): FieldErrors {
  const errors: FieldErrors = {};

  record.times.forEach((time, index) => {
    if (!Number.isInteger(time.usedMin) || time.usedMin < 0 || time.usedMin > MAX_MINUTES_PER_PARTY) {
      errors[`time-${index}`] = "Whole minutes, 0 or more";
    }
  });
  record.behaviour.forEach((entry, index) => {
    if (entry.note.length > NOTE_MAX) errors[`note-${index}`] = `At most ${NOTE_MAX} characters`;
  });
  return errors;
}

/** Extra rules that apply when the session is closed. */
export function validateClosing(record: SessionRecord): FieldErrors {
  const errors = validateSession(record);
  if (!record.attendance.some((a) => a.role === "STUDENT" && a.present)) errors.attendance = "At least one student must be present";
  else if (!record.attendance.some((a) => a.role === "JURY" && a.present)) errors.attendance = "At least one jury member must be present";
  return errors;
}
