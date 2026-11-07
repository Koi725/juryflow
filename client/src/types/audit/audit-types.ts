/** One row of GET /api/admin/audit/logins. */
export type LoginAttempt = {
  username: string;
  success: boolean;
  address: string;
  /** Only on failures: UNKNOWN_USER, WRONG_PASSWORD, INACTIVE_USER or RATE_LIMITED. */
  failureReason?: string | null;
  /** ISO instant. */
  at: string;
};
