import { Suspense } from "react";
import { MinutesPreview } from "@/components/minutes-preview";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <MinutesPreview />
    </Suspense>
  );
}
