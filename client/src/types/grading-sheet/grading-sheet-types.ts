import type { DefenceWithProject } from "@/services/defence/defence-service";
import type { GradingSheet } from "@/types/grading/grading-types";

export type GradingSheetView = {
  juries: DefenceWithProject[];
  sheet: GradingSheet | null;
};
