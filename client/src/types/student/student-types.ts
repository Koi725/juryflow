/** A student account (the students view of the backend UserResponse). */
export type Student = {
  id: number;
  studentNumber: string;
  username: string;
  fullName: string;
  email: string;
  active: boolean;
};

/** Mirrors the backend RegisterStudentRequest record. */
export type RegisterStudentInput = {
  studentNumber: string;
  fullName: string;
  email: string;
  username: string;
  password: string;
};

export type StudentQuery = {
  /** Free text over name, email, username and student number. */
  q?: string;
  active?: boolean;
  page?: number;
  size?: number;
};

/** Mirrors the backend ImportRowStatus enum. */
export type ImportRowStatus = "CREATED" | "SKIPPED_EXISTING" | "ERROR";

/** Mirrors the backend ImportRowResult record. */
export type ImportRowResult = {
  /** 1-based spreadsheet row (the header is row 1). */
  rowNumber: number;
  studentNumber: string;
  username: string;
  status: ImportRowStatus;
  message: string | null;
  /** Set only for accounts really created, and shown once. */
  initialPassword: string | null;
};

/**
 * Mirrors the backend ImportReport record. The import is all-or-nothing:
 * `committed` is true only for a real run without errors; otherwise nothing was written.
 */
export type ImportReport = {
  dryRun: boolean;
  committed: boolean;
  totalRows: number;
  created: number;
  skippedExisting: number;
  errors: number;
  rows: ImportRowResult[];
};

/** Mirrors the backend EnrolmentResult record. */
export type EnrolmentResult = {
  enrolled: number[];
  alreadyEnrolled: number[];
};

export type StudentCapabilities = {
  /** Value for the file input's accept attribute. The API reads .xlsx only; the mock also reads .csv. */
  importAccept: string;
};
