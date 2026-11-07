import { Suspense } from "react";
import { DeliverableReview } from "@/components/deliverable-review";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <DeliverableReview />
    </Suspense>
  );
}
