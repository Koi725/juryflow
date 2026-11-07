import type { Actor, DownloadedFile } from "@/types/common/common-types";
import type { MinutesDocument } from "@/types/minutes/minutes-types";

export interface MinutesService {
  /** Content of the jury minutes. Official once every jury member submitted the scores. */
  getMinutes(actor: Actor, projectId: number): Promise<MinutesDocument>;
  /** The minutes as a PDF (a draft until grading is complete). */
  downloadPdf(actor: Actor, projectId: number): Promise<DownloadedFile>;
  /** Jury or administrator: GRADED becomes CLOSED. */
  closeProject(actor: Actor, projectId: number): Promise<MinutesDocument>;
}
