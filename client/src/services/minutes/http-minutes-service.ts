import type { HttpClient } from "@/services/common/http-client";
import type { MinutesService } from "@/services/minutes/minutes-service";
import type { Actor, DownloadedFile } from "@/types/common/common-types";
import type { MinutesDocument } from "@/types/minutes/minutes-types";

/** The jury minutes from /api/projects/{id}/minutes, the PDF, and closing the project. */
export class HttpMinutesService implements MinutesService {
  constructor(private readonly http: HttpClient) {}

  getMinutes(_actor: Actor, projectId: number): Promise<MinutesDocument> {
    return this.http.get<MinutesDocument>(`/api/projects/${projectId}/minutes`);
  }

  downloadPdf(_actor: Actor, projectId: number): Promise<DownloadedFile> {
    return this.http.download(`/api/projects/${projectId}/minutes.pdf`, `minutes-${projectId}.pdf`);
  }

  closeProject(_actor: Actor, projectId: number): Promise<MinutesDocument> {
    return this.http.post<MinutesDocument>(`/api/projects/${projectId}/close`);
  }
}
