export type HelpScreen = {
  title: string;
  purpose: string;
  /** Who uses this screen. */
  who: string;
  /** What to do here, in order. */
  steps: string[];
};

export type GlossaryEntry = {
  term: string;
  definition: string;
};
