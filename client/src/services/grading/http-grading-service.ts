import type { HttpClient } from "@/services/common/http-client";
import type { GradingService } from "@/services/grading/grading-service";
import type { Actor } from "@/types/common/common-types";
import type { FinalGrade, GradingSheet, ScoreMatrix } from "@/types/grading/grading-types";

/** The jury's grading sheets from /api/projects/{id}/grading and /grades. The server wants the matrix wrapped as {scores}. */
export class HttpGradingService implements GradingService {
  constructor(private readonly http: HttpClient) {}

  getSheet(_actor: Actor, projectId: number): Promise<GradingSheet> {
    return this.http.get<GradingSheet>(`/api/projects/${projectId}/grading`);
  }

  saveScores(_actor: Actor, projectId: number, scores: ScoreMatrix): Promise<GradingSheet> {
    return this.http.put<GradingSheet>(`/api/projects/${projectId}/grading/scores`, { json: { scores } });
  }

  submitScores(_actor: Actor, projectId: number, scores: ScoreMatrix): Promise<GradingSheet> {
    return this.http.post<GradingSheet>(`/api/projects/${projectId}/grading/submit`, { json: { scores } });
  }

  getFinalGrades(_actor: Actor, projectId: number): Promise<FinalGrade[]> {
    return this.http.get<FinalGrade[]>(`/api/projects/${projectId}/grades`);
  }
}
