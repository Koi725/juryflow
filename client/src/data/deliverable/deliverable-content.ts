import type { DeliverableStatus } from "@/services/deliverable/deliverable-status";
import type { Tone } from "@/types/ui/ui-types";

export const deliverableStatusContent: Record<DeliverableStatus, { label: string; tone: Tone }> = {
  NOT_SUBMITTED: { label: "Open", tone: "neutral" },
  OVERDUE: { label: "Overdue", tone: "danger" },
  WAITING: { label: "Waiting for review", tone: "accent" },
  COMMENTED: { label: "Commented", tone: "warning" },
  ACKNOWLEDGED: { label: "Acknowledged", tone: "success" },
};

export const milestoneTypeLabels = { INTERMEDIATE: "Intermediate", FINAL: "Final" };
