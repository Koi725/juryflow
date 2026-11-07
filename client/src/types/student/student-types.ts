export type Student = {
  id: number;
  studentNumber: string;
  username: string;
  fullName: string;
  email: string;
  active: boolean;
};

export type RegisterStudentInput = {
  studentNumber: string;
  fullName: string;
  email: string;
  username: string;
  password: string;
};

/** One data row read from an uploaded .xlsx / .csv file. */
export type ImportRow = {
  /** 1-based row number in the file (the header is row 1). */
  rowNumber: number;
  studentNumber: string;
  fullName: string;
  email: string;
  username: string;
  errors: string[];
};

export type ImportPreview = {
  fileName: string;
  rows: ImportRow[];
  validCount: number;
  errorCount: number;
  /** Set when the file itself is unusable (wrong type, missing columns, empty). */
  fileError: string | null;
};

export type ImportResult = {
  imported: number;
  skipped: number;
};
