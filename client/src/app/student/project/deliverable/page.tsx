import { Suspense } from "react";
import { DeliverableSubmission } from "@/components/deliverable-submission";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <DeliverableSubmission />
    </Suspense>
  );
}
