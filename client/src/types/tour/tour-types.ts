export type TourRole = "student" | "professor" | "admin";

export type TourStep = {
  /** The data-tour attribute of the element to spotlight; null centres the card on the screen. */
  target: string | null;
  title: string;
  body: string;
};
