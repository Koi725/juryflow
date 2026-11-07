/** Mirrors the backend Role enum. */
export type Role = "STUDENT" | "PROFESSOR";

/** Mirrors the backend UserResponse record. */
export type UserResponse = {
  id: number;
  username: string;
  fullName: string;
  email: string;
  role: Role;
  admin: boolean;
  active: boolean;
  /** Only students have one. */
  studentNumber: string | null;
};

/** Account record held by the mock user store (the backend keeps a password hash instead). */
export type UserRecord = UserResponse & {
  password: string;
};
