import { Badge } from "@/components/ui";
import { statusContent } from "@/data/status-badge/status-badge-content";
import type { WorkflowState } from "@/types/project/project-types";

export function StatusBadge({ state }: { state: WorkflowState }) {
  const { label, tone } = statusContent[state];
  return <Badge tone={tone}>{label}</Badge>;
}
