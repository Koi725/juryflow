import type { DefenceWithProject } from "@/services/defence/defence-service";
import type { SessionRecord } from "@/types/defence/defence-types";

export type DefenceSessionView = {
  juries: DefenceWithProject[];
  current: DefenceWithProject | null;
  session: SessionRecord | null;
};
