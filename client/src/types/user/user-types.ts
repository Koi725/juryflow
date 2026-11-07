/** Mirrors the backend UserResponse record. */
export type Role = "STUDENT" | "PROFESSOR";

export type UserResponse = {
  id: number;
  username: string;
  fullName: string;
  email: string;
  role: Role;
  admin: boolean;
};

/** Account record held by the mock user store (the backend keeps a password hash instead). */
export type UserRecord = UserResponse & {
  password: string;
  active: boolean;
  /** Only students have one. The backend users table has no such column yet. */
  studentNumber: string | null;
};
