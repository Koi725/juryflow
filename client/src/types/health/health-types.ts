/** What the connection indicator shows. */
export type ConnectionState = "checking" | "up" | "down";

/** Mirrors the body of GET /api/health. */
export type HealthResponse = {
  status: "UP" | "DOWN";
  database: "UP" | "DOWN";
};
