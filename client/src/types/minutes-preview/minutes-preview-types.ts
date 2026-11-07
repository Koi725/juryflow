import type { DefenceWithProject } from "@/services/defence/defence-service";
import type { MinutesDocument } from "@/types/minutes/minutes-types";

export type MinutesPreviewView = {
  juries: DefenceWithProject[];
  minutes: MinutesDocument | null;
};
