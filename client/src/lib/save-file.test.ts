import { afterEach, describe, expect, it, vi } from "vitest";
import { saveFile } from "@/lib/save-file";

const file = { blob: new Blob(["%PDF-1.4 demo"], { type: "application/pdf" }), fileName: "minutes-7.pdf" };

afterEach(() => {
  delete window.juryflow;
  vi.restoreAllMocks();
});

describe("saveFile", () => {
  it("uses the native Save As dialog of the desktop app when it is there", async () => {
    const bridge = vi.fn(async (_name: string, data: ArrayBuffer) => ({ saved: true, path: `C:\\Users\\me\\minutes-7.pdf (${data.byteLength} bytes)` }));
    window.juryflow = { appVersion: "0.1.0", config: {}, saveFile: bridge };

    expect(await saveFile(file)).toBe(true);
    expect(bridge).toHaveBeenCalledWith("minutes-7.pdf", expect.any(ArrayBuffer));
    expect(bridge.mock.calls[0][1].byteLength).toBe(13);
  });

  it("reports a cancelled dialog", async () => {
    window.juryflow = { appVersion: "0.1.0", config: {}, saveFile: async () => ({ saved: false }) };

    expect(await saveFile(file)).toBe(false);
  });

  it("falls back to a browser download with the file's name", async () => {
    URL.createObjectURL = vi.fn(() => "blob:demo");
    URL.revokeObjectURL = vi.fn();
    const click = vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => undefined);
    let download = "";
    click.mockImplementation(function (this: HTMLAnchorElement) {
      download = this.download;
    });

    expect(await saveFile(file)).toBe(true);
    expect(download).toBe("minutes-7.pdf");
    expect(document.querySelector("a[download]")).toBeNull(); // the temporary link is removed again
  });
});
