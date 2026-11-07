import { Suspense } from "react";
import { ProposalReview } from "@/components/proposal-review";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <ProposalReview />
    </Suspense>
  );
}
