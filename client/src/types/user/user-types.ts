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
  /** True after an administrator set the password: every endpoint but the password change answers 403 until it changed. */
  mustChangePassword: boolean;
};

/** Mirrors POST /api/users/professors. */
export type NewProfessorInput = {
  username: string;
  password: string;
  fullName: string;
  email: string;
  admin: boolean;
};

/** Account record held by the mock user store (the backend keeps a password hash instead). */
export type UserRecord = UserResponse & {
  password: string;
};
