import { Badge, Tooltip } from "@/components/ui";
import { statusContent } from "@/data/status-badge/status-badge-content";
import type { WorkflowState } from "@/types/project/project-types";

/** The state of a project as a coloured chip; hovering (or focusing, with `focusable`) explains what it means. */
export function StatusBadge({ state, focusable = false }: { state: WorkflowState; focusable?: boolean }) {
  const { label, tone, description } = statusContent[state];
  return (
    <Tooltip content={description} focusable={focusable}>
      <Badge tone={tone}>{label}</Badge>
    </Tooltip>
  );
}
