import { Suspense } from "react";
import { StudentsAdmin } from "@/components/students-admin";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <StudentsAdmin />
    </Suspense>
  );
}
