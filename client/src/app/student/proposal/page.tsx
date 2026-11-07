import { Suspense } from "react";
import { ProposalForm } from "@/components/proposal-form";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <ProposalForm />
    </Suspense>
  );
}
