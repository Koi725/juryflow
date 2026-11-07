import type { Actor } from "@/types/common/common-types";
import type { Defence, ScheduleDefenceInput, SessionRecord } from "@/types/defence/defence-types";
import type { ProjectDetail } from "@/types/project/project-types";

export type DefenceWithProject = {
  defence: Defence;
  project: ProjectDetail;
};

export interface DefenceService {
  getDefence(actor: Actor, projectId: number): Promise<Defence | null>;
  /** Every scheduled defence (professors). */
  listDefences(actor: Actor): Promise<DefenceWithProject[]>;
  /** Defences where the caller sits on the jury. */
  listJuriesOf(actor: Actor): Promise<DefenceWithProject[]>;
  /** Supervisor or admin: set date, room and jury. FINAL_SUBMITTED becomes DEFENCE_SCHEDULED. */
  schedule(actor: Actor, input: ScheduleDefenceInput): Promise<Defence>;

  getSession(actor: Actor, projectId: number): Promise<SessionRecord>;
  /** Jury: save the record without closing the session. */
  saveSession(actor: Actor, record: SessionRecord): Promise<SessionRecord>;
  /** Jury: save and close. DEFENCE_SCHEDULED becomes DEFENDED. */
  closeSession(actor: Actor, record: SessionRecord): Promise<SessionRecord>;
}
