import { Suspense } from "react";
import { ProfessorDashboard } from "@/components/professor-dashboard";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <ProfessorDashboard />
    </Suspense>
  );
}
