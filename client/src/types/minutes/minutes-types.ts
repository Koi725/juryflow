import type { PersonRef } from "@/types/common/common-types";
import type { Attendance, BehaviourNote, TimeUsed } from "@/types/defence/defence-types";
import type { FinalGrade } from "@/types/grading/grading-types";
import type { WorkflowState } from "@/types/project/project-types";

export type MinutesDocument = {
  projectId: number;
  projectState: WorkflowState;
  projectTitle: string;
  course: string;
  academicYear: string;
  startsAt: string;
  room: string;
  supervisor: PersonRef | null;
  jury: PersonRef[];
  attendance: Attendance[];
  times: TimeUsed[];
  behaviour: BehaviourNote[];
  finals: FinalGrade[];
  scaleMax: number;
  durationMin: number;
  students: { id: number; fullName: string; studentNumber: string | null }[];
  /** Average score per student for each criterion. */
  criteria: { criterionId: number; name: string; weight: number; scaleMin: number; scaleMax: number; averages: { student: PersonRef; average: number | null }[] }[];
  /** True when grading is complete, so the grades are final. */
  official: boolean;
};
