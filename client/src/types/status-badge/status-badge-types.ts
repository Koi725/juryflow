import type { Tone } from "@/types/ui/ui-types";

export type StatusInfo = {
  label: string;
  tone: Tone;
  /** One or two sentences: what the state means and what comes next (shown as a tooltip). */
  description: string;
};
