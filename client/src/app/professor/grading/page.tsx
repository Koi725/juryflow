import { Suspense } from "react";
import { GradingSheet } from "@/components/grading-sheet";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <GradingSheet />
    </Suspense>
  );
}
