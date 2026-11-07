import type { Actor } from "@/types/common/common-types";
import type { MinutesDocument } from "@/types/minutes/minutes-types";

export interface MinutesService {
  /** Content of the jury minutes. Official once every jury member submitted the scores. */
  getMinutes(actor: Actor, projectId: number): Promise<MinutesDocument>;
  /** Jury or administrator: GRADED becomes CLOSED. */
  closeProject(actor: Actor, projectId: number): Promise<MinutesDocument>;
}
