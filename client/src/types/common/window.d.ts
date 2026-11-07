export {};

declare global {
  interface Window {
    /** Present only inside the Electron shell (exposed by the preload script). */
    juryflow?: {
      appVersion: string;
      config: unknown;
      /** Shows the native Save As dialog and writes the file. `saved` is false when the person cancels. */
      saveFile?: (fileName: string, data: ArrayBuffer) => Promise<{ saved: boolean; path?: string }>;
    };
  }
}
