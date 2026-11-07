import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { AuthProvider } from "@/components/auth";
import { AppShell } from "./app-shell";
import { shellContent } from "@/data/app-shell/app-shell-content";
import { routes } from "@/data/app-shell/routes";
import { demoUser, renderAs } from "@/test-utils/render";
import { withoutTrailingSlash } from "@/test-utils/links";
import { nav, routerMock } from "@/test-utils/navigation-mock";

describe("AppShell", () => {
  it("shows the student navigation, the user and the active page", async () => {
    nav.pathname = routes.projectDetail;
    renderAs("ana", <AppShell area="student"><p>page body</p></AppShell>);

    expect(await screen.findByText("page body")).toBeInTheDocument();
    expect(screen.getByText("Ana Silva")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Project" })).toHaveAttribute("aria-current", "page");
    expect(screen.queryByRole("link", { name: "Editions" })).not.toBeInTheDocument();
    expect(await screen.findByText(/Project course 2025\/2026/)).toBeInTheDocument();
  });

  it("shows administration links only to admins", async () => {
    renderAs("marta", <AppShell area="admin"><p>admin page</p></AppShell>);
    expect(await screen.findByRole("link", { name: "Students" })).toBeInTheDocument();
  });

  it("hides administration links from a plain professor and blocks the admin area", async () => {
    renderAs("carlos", <AppShell area="admin"><p>admin page</p></AppShell>);

    expect(await screen.findByText(shellContent.denied.title)).toBeInTheDocument();
    expect(screen.queryByText("admin page")).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Editions" })).not.toBeInTheDocument();
  });

  it("blocks a student from the professor area", async () => {
    renderAs("ana", <AppShell area="professor"><p>professor page</p></AppShell>);

    expect(await screen.findByText(shellContent.denied.title)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: shellContent.denied.action })).toHaveAttribute("href", withoutTrailingSlash(routes.studentDashboard));
  });

  it("redirects to the login screen when nobody is signed in", async () => {
    render(<AuthProvider><AppShell area="student"><p>secret</p></AppShell></AuthProvider>);

    await waitFor(() => expect(routerMock.replace).toHaveBeenCalledWith(routes.login));
    expect(screen.queryByText("secret")).not.toBeInTheDocument();
  });

  it("signs out and goes back to the login screen", async () => {
    renderAs("carlos", <AppShell area="professor"><p>body</p></AppShell>);

    await userEvent.click(await screen.findByRole("button", { name: shellContent.signOut }));

    await waitFor(() => expect(routerMock.replace).toHaveBeenCalledWith(routes.login));
    expect(demoUser("carlos").role).toBe("PROFESSOR");
  });
});
