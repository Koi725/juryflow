import type { DefenceRecord, SessionDraft } from "@/types/defence/defence-types";

export const defenceSeed: DefenceRecord[] = [
  { projectId: 6, startsAt: "2027-06-18T10:00:00Z", room: "Room B2.04", durationMin: 45, juryIds: [1, 2, 4] },
  { projectId: 7, startsAt: "2027-05-12T14:00:00Z", room: "Room B2.04", durationMin: 45, juryIds: [1, 2, 3] },
];

export const sessionSeed: SessionDraft[] = [
  {
    projectId: 7,
    closed: true,
    attendance: [
      { personId: 25, role: "STUDENT", present: true },
      { personId: 26, role: "STUDENT", present: true },
      { personId: 1, role: "JURY", present: true },
      { personId: 2, role: "JURY", present: true },
      { personId: 3, role: "JURY", present: true },
      { personId: 4, role: "SUPERVISOR", present: true },
    ],
    times: [
      { party: "Paulo Reis", plannedMin: 10, usedMin: 11 },
      { party: "Rita Sousa", plannedMin: 10, usedMin: 9 },
      { party: "Jury questions", plannedMin: 15, usedMin: 17 },
      { party: "Deliberation", plannedMin: 10, usedMin: 8 },
    ],
    behaviour: [
      { studentId: 25, note: "Clear and well prepared." },
      { studentId: 26, note: "Needed prompting on the safety design." },
    ],
  },
];
