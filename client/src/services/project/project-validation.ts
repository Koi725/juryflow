import type { FieldErrors } from "@/types/common/common-types";
import type { ProposalDecision, ProposalInput } from "@/types/project/project-types";

export const THEME_MIN = 5;
export const THEME_MAX = 120;
export const SUMMARY_MIN = 30;
export const SUMMARY_MAX = 1500;
export const GROUP_MIN = 2;
export const GROUP_MAX = 5;
export const COMMENT_MIN = 5;
export const COMMENT_MAX = 1000;

export function validateProposal(input: ProposalInput): FieldErrors {
  const errors: FieldErrors = {};
  const theme = input.theme.trim();
  const summary = input.summary.trim();

  if (theme.length < THEME_MIN || theme.length > THEME_MAX) errors.theme = `Theme must have ${THEME_MIN} to ${THEME_MAX} characters`;
  if (summary.length < SUMMARY_MIN || summary.length > SUMMARY_MAX) errors.summary = `Summary must have ${SUMMARY_MIN} to ${SUMMARY_MAX} characters`;

  const unique = new Set(input.memberIds);
  if (unique.size !== input.memberIds.length) errors.members = "A student appears twice in the group";
  else if (unique.size < GROUP_MIN || unique.size > GROUP_MAX) errors.members = `A group has ${GROUP_MIN} to ${GROUP_MAX} students`;
  return errors;
}

export function validateDecision(input: ProposalDecision): FieldErrors {
  const errors: FieldErrors = {};
  const comment = input.comment.trim();

  if (input.decision !== "APPROVE" && (comment.length < COMMENT_MIN || comment.length > COMMENT_MAX)) {
    errors.comment = `Explain the decision in ${COMMENT_MIN} to ${COMMENT_MAX} characters`;
  }
  if (comment.length > COMMENT_MAX) errors.comment = `At most ${COMMENT_MAX} characters`;
  if (input.decision === "APPROVE" && !input.supervisorId) errors.supervisorId = "Choose the supervisor";
  return errors;
}
