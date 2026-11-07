import { Suspense } from "react";
import { EditionAdmin } from "@/components/edition-admin";

export default function Page() {
  return (
    <Suspense fallback={null}>
      <EditionAdmin />
    </Suspense>
  );
}
