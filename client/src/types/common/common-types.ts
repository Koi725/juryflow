/** Field name -> message, used by client-side and service validation. */
export type FieldErrors = Record<string, string>;

/** Reference to a person shown by name in lists and headers. */
export type PersonRef = {
  id: number;
  fullName: string;
};

/** The caller as seen by services (mirrors the backend AuthenticatedUser). */
export type Actor = {
  userId: number;
  role: "STUDENT" | "PROFESSOR";
  admin: boolean;
};

/** Mirrors the backend PageResponse record. */
export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

/** A file received from the server (a deliverable or the minutes PDF). */
export type DownloadedFile = {
  blob: Blob;
  fileName: string;
};
