import type { FieldErrors } from "@/types/common/common-types";
import type {
  CriterionInput,
  Edition,
  GradingScale,
  Milestone,
  MilestoneInput,
  NewEditionInput,
} from "@/types/edition/edition-types";

const ACADEMIC_YEAR = /^(\d{4})\/(\d{4})$/;
export const WEIGHT_TOTAL = 100;

export function validateNewEdition(input: NewEditionInput, existing: Edition[]): FieldErrors {
  const errors: FieldErrors = {};
  if (!input.courseId) errors.courseId = "Choose a course";

  const match = ACADEMIC_YEAR.exec(input.academicYear.trim());
  if (!match) {
    errors.academicYear = "Use the format 2026/2027";
  } else if (Number(match[2]) !== Number(match[1]) + 1) {
    errors.academicYear = "The second year must follow the first";
  } else if (existing.some((e) => e.course.id === input.courseId && e.academicYear === input.academicYear.trim())) {
    errors.academicYear = "This course already has an edition for that year";
  }
  return errors;
}

export function validateMilestone(input: MilestoneInput, others: Milestone[]): FieldErrors {
  const errors: FieldErrors = {};
  const name = input.name.trim();
  if (name.length < 2 || name.length > 80) errors.name = "Name must have 2 to 80 characters";
  else if (others.some((m) => m.id !== input.id && m.name.toLowerCase() === name.toLowerCase())) {
    errors.name = "Another milestone has this name";
  }
  if (Number.isNaN(Date.parse(input.deadline))) errors.deadline = "Enter a valid deadline";
  if (input.type === "FINAL" && others.some((m) => m.id !== input.id && m.type === "FINAL")) {
    errors.type = "The edition already has a final submission";
  }
  return errors;
}

export function validateCriteria(criteria: CriterionInput[], scale: GradingScale): FieldErrors {
  const errors: FieldErrors = {};
  if (criteria.length === 0) errors.criteria = "Add at least one criterion";

  criteria.forEach((criterion, index) => {
    if (criterion.name.trim().length < 2) errors[`name-${index}`] = "Name is required";
    if (!Number.isFinite(criterion.weight) || criterion.weight <= 0 || criterion.weight > WEIGHT_TOTAL) {
      errors[`weight-${index}`] = "Weight must be between 1 and 100";
    }
  });

  const names = criteria.map((c) => c.name.trim().toLowerCase());
  names.forEach((name, index) => {
    if (name && names.indexOf(name) !== index) errors[`name-${index}`] = "Duplicate criterion name";
  });

  const total = criteria.reduce((sum, c) => sum + (Number.isFinite(c.weight) ? c.weight : 0), 0);
  if (criteria.length > 0 && total !== WEIGHT_TOTAL) errors.criteria = `Weights add up to ${total}, they must add up to ${WEIGHT_TOTAL}`;

  if (!Number.isFinite(scale.min) || !Number.isFinite(scale.max) || scale.min >= scale.max) {
    errors.scale = "The maximum must be greater than the minimum";
  }
  return errors;
}
