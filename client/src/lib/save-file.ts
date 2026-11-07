import type { DownloadedFile } from "@/types/common/common-types";

/**
 * Hands a downloaded file to the person: the native Save As dialog in the desktop app,
 * the browser's download in a normal tab. Returns false when the person cancelled the dialog.
 */
export async function saveFile(file: DownloadedFile): Promise<boolean> {
  const bridge = typeof window === "undefined" ? undefined : window.juryflow;
  if (bridge?.saveFile) {
    const result = await bridge.saveFile(file.fileName, await file.blob.arrayBuffer());
    return result.saved;
  }

  const url = URL.createObjectURL(file.blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = file.fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
  return true;
}
