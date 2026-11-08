"use client";

import { useEffect, useState } from "react";
import { ProgressBar } from "@/components/ui";
import { deliverableSubmissionContent as c } from "@/data/deliverable-submission/deliverable-submission-content";

/**
 * The upload goes through fetch, which reports no progress, so the bar eases towards 90% while the request runs
 * and completes when it ends. It tells the person that something is happening and roughly how it is going.
 */
export function UploadProgress({ fileName }: { fileName: string }) {
  const [value, setValue] = useState(4);

  useEffect(() => {
    const timer = setInterval(() => setValue((current) => current + (90 - current) * 0.07), 150);
    return () => clearInterval(timer);
  }, []);

  return (
    <div className="upload">
      <p className="upload__text" role="status">{c.uploading(fileName)}</p>
      <ProgressBar value={value} label={c.uploadLabel} />
    </div>
  );
}
