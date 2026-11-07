import type { LoginAttempt } from "@/types/audit/audit-types";

/** A few earlier sign-in attempts for the mock login activity screen. */
export const loginAttemptSeed: LoginAttempt[] = [
  { username: "marta", success: true, address: "10.0.0.12", at: "2027-05-20T08:12:00Z" },
  { username: "ana", success: true, address: "10.0.0.31", at: "2027-05-20T07:58:00Z" },
  { username: "bruno", success: false, failureReason: "WRONG_PASSWORD", address: "10.0.0.45", at: "2027-05-19T21:40:00Z" },
  { username: "bruno", success: true, address: "10.0.0.45", at: "2027-05-19T21:41:00Z" },
  { username: "carlos", success: true, address: "10.0.0.20", at: "2027-05-19T16:03:00Z" },
  { username: "admin", success: false, failureReason: "UNKNOWN_USER", address: "203.0.113.9", at: "2027-05-18T03:15:00Z" },
];
