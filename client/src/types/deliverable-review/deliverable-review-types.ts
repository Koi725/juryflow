import type { ReviewItem } from "@/services/deliverable/deliverable-service";

export type DeliverableReviewView = {
  awaiting: ReviewItem[];
  item: ReviewItem | null;
};
