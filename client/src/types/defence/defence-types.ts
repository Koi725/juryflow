import type { PersonRef } from "@/types/common/common-types";

export type Defence = {
  projectId: number;
  /** ISO instant. */
  startsAt: string;
  room: string;
  durationMin: number;
  jury: PersonRef[];
};

export type ScheduleDefenceInput = {
  projectId: number;
  /** yyyy-mm-dd */
  date: string;
  /** hh:mm */
  time: string;
  room: string;
  durationMin: number;
  juryIds: number[];
};

export type ParticipantRole = "STUDENT" | "JURY" | "SUPERVISOR";

export type Attendance = {
  person: PersonRef;
  role: ParticipantRole;
  present: boolean;
};

export type TimeUsed = {
  party: string;
  plannedMin: number;
  usedMin: number;
};

export type BehaviourNote = {
  student: PersonRef;
  note: string;
};

export type SessionRecord = {
  projectId: number;
  attendance: Attendance[];
  times: TimeUsed[];
  behaviour: BehaviourNote[];
  closed: boolean;
};

export type DefenceRecord = {
  projectId: number;
  startsAt: string;
  room: string;
  durationMin: number;
  juryIds: number[];
};

export type SessionDraft = {
  projectId: number;
  closed: boolean;
  attendance: { personId: number; role: ParticipantRole; present: boolean }[];
  times: TimeUsed[];
  behaviour: { studentId: number; note: string }[];
};
