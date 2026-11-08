import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { DefenceScheduling } from "@/components/defence-scheduling";
import { EditionAdmin } from "@/components/edition-admin";
import { EditionComparison } from "@/components/edition-comparison";
import { GradingSheet } from "@/components/grading-sheet";
import { LoginActivity } from "@/components/login-activity";
import { MinutesPreview } from "@/components/minutes-preview";
import { ProfessorDashboard } from "@/components/professor-dashboard";
import { ProfessorsAdmin } from "@/components/professors-admin";
import { ProjectDetail } from "@/components/project-detail";
import { StudentDashboard } from "@/components/student-dashboard";
import { StudentsAdmin } from "@/components/students-admin";
import { uiContent } from "@/data/ui/ui-content";
import { renderAs } from "@/test-utils/render";
import { stallServices } from "@/test-utils/stall";
import type { ReactElement } from "react";

const pending = new Promise<never>(() => undefined);

/** A data screen shows a skeleton, never a blank page or a bare "Loading...", while its data is on the way. */
describe("every data screen shows a skeleton while it loads", () => {
  const screens: [string, string, () => ReactElement][] = [
    ["student dashboard", "ana", () => <StudentDashboard />],
    ["project detail", "ana", () => <ProjectDetail />],
    ["professor dashboard", "carlos", () => <ProfessorDashboard />],
    ["defence scheduling", "carlos", () => <DefenceScheduling />],
    ["grading sheet", "carlos", () => <GradingSheet />],
    ["minutes", "carlos", () => <MinutesPreview />],
    ["edition comparison", "carlos", () => <EditionComparison />],
    ["edition admin", "marta", () => <EditionAdmin />],
    ["students admin", "marta", () => <StudentsAdmin />],
    ["professors admin", "marta", () => <ProfessorsAdmin />],
    ["login activity", "marta", () => <LoginActivity />],
  ];

  it.each(screens)("%s", async (_name, user, element) => {
    stallServices(pending);

    const { container } = renderAs(user, element());

    const status = await screen.findByRole("status", { busy: true });
    expect(status).toHaveTextContent(uiContent.loading);
    expect(container.querySelector(".skeleton")).not.toBeNull();
  });
});
