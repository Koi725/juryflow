import { Suspense } from "react";
import { StudentDashboard } from "@/components/student-dashboard";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <StudentDashboard />
    </Suspense>
  );
}
