export {};

declare global {
  interface Window {
    /** Present only inside the Electron shell (exposed by the preload script). */
    juryflow?: {
      appVersion: string;
      config: unknown;
    };
  }
}
