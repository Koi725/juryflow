import { Suspense } from "react";
import { DevScreens } from "@/components/dev-screens";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <DevScreens />
    </Suspense>
  );
}
