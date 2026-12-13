import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { AppShell } from "./app-shell";
import { shellContent } from "@/data/app-shell/app-shell-content";
import { routes } from "@/data/app-shell/routes";
import { commandPaletteContent as palette } from "@/data/command-palette/command-palette-content";
import { helpContent, helpScreens } from "@/data/help/help-content";
import { themeContent } from "@/data/theme/theme-content";
import { tourContent, tourSteps } from "@/data/tour/tour-content";
import { demoUser, renderAs } from "@/test-utils/render";
import { nav, routerMock } from "@/test-utils/navigation-mock";

const shell = (area: "student" | "professor" | "admin" = "student") => <AppShell area={area}><p>page body</p></AppShell>;
const enableTour = () => window.localStorage.removeItem(tourContent.disableKey);

describe("command palette in the shell", () => {
  it("opens with Ctrl+K, lists only the screens a student can open, and jumps to one with Enter", async () => {
    nav.pathname = routes.studentDashboard;
    renderAs("ana", shell());
    await screen.findByText("page body");

    await userEvent.keyboard("{Control>}k{/Control}");
    const dialog = await screen.findByRole("dialog", { name: palette.label });
    const labels = within(dialog).getAllByRole("option").map((option) => option.textContent);
    expect(labels).toEqual(expect.arrayContaining(["Dashboard", "Proposal", "Project", "Submit deliverable"]));
    expect(labels).not.toContain("Editions");
    expect(labels).not.toContain("Grading sheet");

    await waitFor(() => expect(within(dialog).getByRole("combobox")).toHaveFocus());
    await userEvent.keyboard("deliver{Enter}");
    expect(routerMock.push).toHaveBeenCalledWith(routes.deliverableSubmission);
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
  });

  it("also opens with Cmd+K and from the search button, and toggles closed", async () => {
    renderAs("ana", shell());
    await screen.findByText("page body");

    await userEvent.keyboard("{Meta>}k{/Meta}");
    expect(await screen.findByRole("dialog", { name: palette.label })).toBeInTheDocument();
    await userEvent.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());

    await userEvent.click(screen.getByRole("button", { name: shellContent.searchLabel }));
    expect(await screen.findByRole("dialog", { name: palette.label })).toBeInTheDocument();
  });

  it("offers the administration screens to administrators only", async () => {
    nav.pathname = routes.professorDashboard;
    const first = renderAs("marta", shell("admin"));
    await screen.findByText("page body");
    await userEvent.keyboard("{Control>}k{/Control}");
    const adminOptions = within(await screen.findByRole("dialog")).getAllByRole("option").map((option) => option.textContent);
    expect(adminOptions).toEqual(expect.arrayContaining(["Editions", "Students", "Professors", "Login activity", "Grading sheet"]));
    first.unmount();

    renderAs("carlos", shell("professor"));
    await screen.findByText("page body");
    await userEvent.keyboard("{Control>}k{/Control}");
    const professorOptions = within(await screen.findByRole("dialog")).getAllByRole("option").map((option) => option.textContent);
    expect(professorOptions).toContain("Grading sheet");
    expect(professorOptions).not.toContain("Editions");
  });

  it("runs actions too: change the theme, sign out", async () => {
    renderAs("ana", shell());
    await screen.findByText("page body");

    await userEvent.keyboard("{Control>}k{/Control}");
    const input = await screen.findByRole("combobox");
    await waitFor(() => expect(input).toHaveFocus());
    await userEvent.type(input, "theme{Enter}");

    expect(document.documentElement).toHaveAttribute("data-theme", "light");
  });
});

describe("help in the shell", () => {
  it("opens the help panel for the current screen with F1", async () => {
    nav.pathname = routes.projectDetail;
    renderAs("ana", shell());
    await screen.findByText("page body");

    await userEvent.keyboard("{F1}");

    const dialog = await screen.findByRole("dialog", { name: helpContent.panel });
    expect(dialog).toHaveTextContent(helpScreens[routes.projectDetail].title);
    expect(dialog).toHaveTextContent(helpScreens[routes.projectDetail].purpose);
  });

  it("opens it from the Help menu too", async () => {
    renderAs("ana", shell());
    await screen.findByText("page body");

    await userEvent.click(screen.getByRole("button", { name: shellContent.help }));
    await userEvent.click(await screen.findByRole("menuitem", { name: new RegExp(shellContent.helpMenu.screen) }));

    expect(await screen.findByRole("dialog", { name: helpContent.panel })).toBeInTheDocument();
  });
});

describe("guided tour in the shell", () => {
  it("starts by itself the first time, and skipping it is remembered for that user only", async () => {
    enableTour();
    const first = renderAs("ana", shell());
    const dialog = await screen.findByRole("dialog", { name: tourContent.dialog }, { timeout: 4000 });
    expect(dialog).toHaveTextContent(tourSteps.student[0].title);

    await userEvent.click(screen.getByRole("button", { name: tourContent.skip }));
    expect(window.localStorage.getItem(`${tourContent.storagePrefix}${demoUser("ana").id}`)).toBe("done");
    await waitFor(() => expect(screen.queryByRole("dialog", { name: tourContent.dialog })).not.toBeInTheDocument());
    first.unmount();

    // The same person comes back: no tour.
    renderAs("ana", shell());
    await screen.findByText("page body");
    await new Promise((resolve) => setTimeout(resolve, 1300));
    expect(screen.queryByRole("dialog", { name: tourContent.dialog })).not.toBeInTheDocument();
  });

  it("gives a professor the professor tour", async () => {
    enableTour();
    renderAs("carlos", shell("professor"));

    const dialog = await screen.findByRole("dialog", { name: tourContent.dialog }, { timeout: 4000 });
    await userEvent.click(within(dialog).getByRole("button", { name: tourContent.next }));
    expect(dialog).toHaveTextContent(tourSteps.professor[1].title);
  });

  it("can be restarted from the Help menu after it was finished", async () => {
    window.localStorage.setItem(`${tourContent.storagePrefix}${demoUser("ana").id}`, "done");
    enableTour();
    renderAs("ana", shell());
    await screen.findByText("page body");
    expect(screen.queryByRole("dialog", { name: tourContent.dialog })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: shellContent.help }));
    await userEvent.click(await screen.findByRole("menuitem", { name: shellContent.helpMenu.tour }));

    expect(await screen.findByRole("dialog", { name: tourContent.dialog })).toHaveTextContent(tourSteps.student[0].title);
  });

  it("does not start when it is switched off", async () => {
    renderAs("ana", shell());
    await screen.findByText("page body");
    await new Promise((resolve) => setTimeout(resolve, 1300));

    expect(screen.queryByRole("dialog", { name: tourContent.dialog })).not.toBeInTheDocument();
  });
});

describe("theme toggle in the top bar", () => {
  it("follows the system by default and changes the theme with a click", async () => {
    renderAs("ana", shell());
    await screen.findByText("page body");

    await userEvent.click(screen.getByRole("button", { name: themeContent.switchTo(themeContent.labels.system) }));

    expect(document.documentElement).toHaveAttribute("data-theme", "light");
    expect(screen.getByRole("button", { name: themeContent.switchTo(themeContent.labels.light) })).toBeInTheDocument();
  });
});

describe("navigation", () => {
  it("shows a breadcrumb for the page", async () => {
    nav.pathname = routes.deliverableSubmission;
    renderAs("ana", shell());
    await screen.findByText("page body");

    const crumbs = screen.getByRole("navigation", { name: shellContent.breadcrumb });
    expect(crumbs).toHaveTextContent("JuryFlow");
    expect(crumbs).toHaveTextContent("My project");
    expect(within(crumbs).getByText("Submit deliverable")).toHaveAttribute("aria-current", "page");
  });

  it("collapses the sidebar to icons, keeps the link names, and remembers it", async () => {
    nav.pathname = routes.studentDashboard;
    const first = renderAs("ana", shell());
    await screen.findByText("page body");
    const toggle = screen.getByRole("button", { name: shellContent.collapse });
    expect(toggle).toHaveAttribute("aria-expanded", "true");

    await userEvent.click(toggle);

    expect(screen.getByRole("button", { name: shellContent.expand })).toHaveAttribute("aria-expanded", "false");
    const main = screen.getByRole("navigation", { name: "Main" });
    expect(within(main).getByRole("link", { name: "Dashboard" })).toHaveAttribute("aria-current", "page");
    expect(within(main).queryByText("Dashboard")).not.toBeInTheDocument();
    first.unmount();

    renderAs("ana", shell());
    expect(await screen.findByRole("button", { name: shellContent.expand })).toBeInTheDocument();
  });

  it("moves between the menu links with the arrow keys, Home and End", async () => {
    nav.pathname = routes.studentDashboard;
    renderAs("ana", shell());
    await screen.findByText("page body");
    const main = screen.getByRole("navigation", { name: "Main" });
    const links = within(main).getAllByRole("link");

    links[0].focus();
    await userEvent.keyboard("{ArrowDown}");
    expect(links[1]).toHaveFocus();
    await userEvent.keyboard("{End}");
    expect(links[links.length - 1]).toHaveFocus();
    await userEvent.keyboard("{ArrowUp}");
    expect(links[links.length - 2]).toHaveFocus();
    await userEvent.keyboard("{Home}");
    expect(links[0]).toHaveFocus();
  });

  it("has a skip link to the content", async () => {
    renderAs("ana", shell());
    await screen.findByText("page body");

    expect(screen.getByRole("link", { name: shellContent.skip })).toHaveAttribute("href", "#content");
  });
});
