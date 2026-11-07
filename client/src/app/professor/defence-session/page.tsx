import { Suspense } from "react";
import { DefenceSession } from "@/components/defence-session";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <DefenceSession />
    </Suspense>
  );
}
