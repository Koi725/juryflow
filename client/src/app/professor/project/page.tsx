import { Suspense } from "react";
import { ProjectDetail } from "@/components/project-detail";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <ProjectDetail />
    </Suspense>
  );
}
