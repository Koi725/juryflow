import type { HttpClient } from "@/services/common/http-client";
import { withFieldNames } from "@/services/common/field-names";
import type { DefenceService, DefenceWithProject } from "@/services/defence/defence-service";
import type { Actor } from "@/types/common/common-types";
import type { Defence, ScheduleDefenceInput, SessionRecord } from "@/types/defence/defence-types";

const SCHEDULE_FIELDS = { juryIds: "jury" };

/** The server wants ids, not people: this is the body of PUT /session and POST /session/close. */
function sessionBody(record: SessionRecord) {
  return {
    attendance: record.attendance.map((entry) => ({ personId: entry.person.id, role: entry.role, present: entry.present })),
    times: record.times.map((entry) => ({ party: entry.party, plannedMin: entry.plannedMin, usedMin: entry.usedMin })),
    behaviour: record.behaviour.map((entry) => ({ studentId: entry.student.id, note: entry.note })),
  };
}

/** Defences and the session record from /api/projects/{id}/defence|session and /api/defences. */
export class HttpDefenceService implements DefenceService {
  constructor(private readonly http: HttpClient) {}

  /** 204 means there is no defence yet. */
  getDefence(_actor: Actor, projectId: number): Promise<Defence | null> {
    return this.http.getOrNull<Defence>(`/api/projects/${projectId}/defence`);
  }

  listDefences(_actor: Actor): Promise<DefenceWithProject[]> {
    return this.http.get<DefenceWithProject[]>("/api/defences");
  }

  listJuriesOf(_actor: Actor): Promise<DefenceWithProject[]> {
    return this.http.get<DefenceWithProject[]>("/api/defences/jury");
  }

  schedule(_actor: Actor, input: ScheduleDefenceInput): Promise<Defence> {
    return withFieldNames(SCHEDULE_FIELDS, () =>
      this.http.put<Defence>(`/api/projects/${input.projectId}/defence`, {
        json: { date: input.date, time: input.time, room: input.room.trim(), durationMin: input.durationMin, juryIds: input.juryIds },
      }),
    );
  }

  getSession(_actor: Actor, projectId: number): Promise<SessionRecord> {
    return this.http.get<SessionRecord>(`/api/projects/${projectId}/session`);
  }

  saveSession(_actor: Actor, record: SessionRecord): Promise<SessionRecord> {
    return this.http.put<SessionRecord>(`/api/projects/${record.projectId}/session`, { json: sessionBody(record) });
  }

  closeSession(_actor: Actor, record: SessionRecord): Promise<SessionRecord> {
    return this.http.post<SessionRecord>(`/api/projects/${record.projectId}/session/close`, { json: sessionBody(record) });
  }
}
