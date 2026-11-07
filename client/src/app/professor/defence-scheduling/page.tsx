import { Suspense } from "react";
import { DefenceScheduling } from "@/components/defence-scheduling";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <DefenceScheduling />
    </Suspense>
  );
}
