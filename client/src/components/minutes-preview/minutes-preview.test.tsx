import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { MinutesPreview } from "./minutes-preview";
import { minutesPreviewContent as c } from "@/data/minutes-preview/minutes-preview-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";
import { readFileSync } from "node:fs";
import path from "node:path";

const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };
const paper = () => within(screen.getByRole("article", { name: c.heading }));

describe("MinutesPreview", () => {
  it("renders the document sections, a draft marker and provisional grades while grading is open", async () => {
    renderAs("carlos", <MinutesPreview />, "id=7");

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByText(c.draft)).toBeInTheDocument();
    for (const heading of [c.juryHeading, c.attendanceHeading, c.timesHeading, c.behaviourHeading, c.gradesHeading, c.signatureHeading]) {
      expect(paper().getByRole("heading", { level: 3, name: heading })).toBeInTheDocument();
    }
    expect(paper().getAllByRole("row", { name: /Paulo Reis/ }).length).toBeGreaterThan(1);
    expect(paper().getAllByText(`(${c.provisional})`).length).toBeGreaterThan(0);
    expect(paper().getByText("Clear and well prepared.", { exact: false })).toBeInTheDocument();
  });

  it("has a signature line for every jury member", async () => {
    renderAs("carlos", <MinutesPreview />, "id=7");
    await screen.findByText(c.draft);

    const signatures = within(paper().getByRole("heading", { name: c.signatureHeading }).closest("section")!);
    for (const name of ["Marta Costa", "Carlos Mendes", "Rui Alves"]) {
      expect(signatures.getByText(name)).toBeInTheDocument();
    }
  });

  it("prints through the browser", async () => {
    const print = vi.spyOn(window, "print").mockImplementation(() => undefined);
    renderAs("carlos", <MinutesPreview />, "id=7");

    await userEvent.click(await screen.findByRole("button", { name: c.print }));

    expect(print).toHaveBeenCalledOnce();
    print.mockRestore();
  });

  it("ships print styles that hide the app chrome", () => {
    const css = readFileSync(path.join(__dirname, "../../tailwind/components/minutes-preview/minutes-preview.css"), "utf8");

    expect(css).toMatch(/@media print/);
    expect(css).toMatch(/\.shell__sidebar/);
    expect(css).toMatch(/\.minutes__toolbar/);
  });

  it("is official after grading and lets the jury close the project", async () => {
    const grades = { 25: { 1: 12, 2: 12, 3: 12, 4: 12 }, 26: { 1: 12, 2: 12, 3: 12, 4: 12 } };
    await getServices().grading.submitScores(carlos, 7, grades);
    renderAs("carlos", <MinutesPreview />, "id=7");

    expect(await screen.findByRole("button", { name: c.closeProject })).toBeInTheDocument();
    expect(screen.queryByText(c.draft)).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.closeProject }));

    expect(await screen.findByText(c.closed)).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 7)).state).toBe("CLOSED");
    expect(screen.queryByRole("button", { name: c.closeProject })).not.toBeInTheDocument();
  });

  it("explains that minutes do not exist before the session was closed", async () => {
    renderAs("carlos", <MinutesPreview />, "id=6");

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
  });

  it("downloads the minutes PDF through the save bridge and says so", async () => {
    const bridge = vi.fn(async () => ({ saved: true, path: "C:\\minutes-7.pdf" }));
    window.juryflow = { appVersion: "0.1.0", config: {}, saveFile: bridge };
    renderAs("carlos", <MinutesPreview />, "id=7");
    await screen.findByText(c.draft);

    await userEvent.click(screen.getByRole("button", { name: c.downloadPdf }));

    expect(await screen.findByText(c.pdfSaved)).toBeInTheDocument();
    expect(bridge).toHaveBeenCalledWith("minutes-7.pdf", expect.any(ArrayBuffer));
    delete window.juryflow;
  });

  it("shows the friendly message when the PDF cannot be produced", async () => {
    renderAs("carlos", <MinutesPreview />, "id=7");
    await screen.findByText(c.draft);
    vi.spyOn(getServices().minutes, "downloadPdf").mockRejectedValue(Object.assign(new Error("raw"), { name: "ConflictError" }));

    await userEvent.click(screen.getByRole("button", { name: c.downloadPdf }));

    expect(await screen.findByRole("alert")).toBeInTheDocument();
  });
});
