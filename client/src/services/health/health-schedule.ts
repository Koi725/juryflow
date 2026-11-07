export const HEALTHY_INTERVAL_MS = 30_000;
export const FIRST_RETRY_MS = 5_000;
export const MAX_RETRY_MS = 120_000;

/** Time to the next check: a modest fixed interval while the server is up, exponential back-off while it is not. */
export function nextCheckDelay(consecutiveFailures: number): number {
  if (consecutiveFailures <= 0) return HEALTHY_INTERVAL_MS;
  return Math.min(FIRST_RETRY_MS * 2 ** (consecutiveFailures - 1), MAX_RETRY_MS);
}
