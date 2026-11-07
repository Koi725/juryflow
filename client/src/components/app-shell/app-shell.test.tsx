import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { AuthProvider } from "@/components/auth";
import { AppShell } from "./app-shell";
import { shellContent } from "@/data/app-shell/app-shell-content";
import { routes } from "@/data/app-shell/routes";
import { forcedPasswordContent as forced } from "@/data/account/forced-password-content";
import { accountContent } from "@/data/account/account-content";
import { DEMO_PASSWORD } from "@/data/user/user-data";
import { getServices } from "@/services";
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
    expect(await screen.findByText(/Project course 2026\/2027/)).toBeInTheDocument();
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

  describe("forced password change", () => {
    const newcomer = () => ({ ...demoUser("ana"), mustChangePassword: true });

    it("shows only the password screen while mustChangePassword is set", async () => {
      render(<AuthProvider initialUser={newcomer()}><AppShell area="student"><p>page body</p></AppShell></AuthProvider>);

      expect(await screen.findByRole("heading", { level: 1, name: forced.title })).toBeInTheDocument();
      expect(screen.queryByText("page body")).not.toBeInTheDocument();
      expect(screen.queryByRole("navigation", { name: "Main" })).not.toBeInTheDocument();
    });

    it("lets the person in once the password is changed", async () => {
      await getServices().auth.login({ username: "ana", password: DEMO_PASSWORD });
      const mustChange = vi.spyOn(getServices().auth, "me");
      mustChange.mockResolvedValue({ ...demoUser("ana"), mustChangePassword: false });
      render(<AuthProvider initialUser={newcomer()}><AppShell area="student"><p>page body</p></AppShell></AuthProvider>);

      await userEvent.type(await screen.findByLabelText(new RegExp(accountContent.current)), DEMO_PASSWORD);
      await userEvent.type(screen.getByLabelText(new RegExp(accountContent.next)), "brand-new-pass");
      await userEvent.type(screen.getByLabelText(new RegExp(accountContent.confirmation)), "brand-new-pass");
      await userEvent.click(screen.getByRole("button", { name: accountContent.submit }));

      expect(await screen.findByText("page body")).toBeInTheDocument();
    });

    it("switches to the password screen when the server answers PASSWORD_CHANGE_REQUIRED", async () => {
      let notify: () => void = () => undefined;
      vi.spyOn(getServices().auth, "onPasswordChangeRequired").mockImplementation((listener) => {
        notify = listener;
        return () => undefined;
      });
      renderAs("ana", <AppShell area="student"><p>page body</p></AppShell>);
      expect(await screen.findByText("page body")).toBeInTheDocument();

      act(() => notify());

      expect(await screen.findByRole("heading", { level: 1, name: forced.title })).toBeInTheDocument();
    });
  });

  it("shows the mock notice only with mock data", async () => {
    renderAs("ana", <AppShell area="student"><p>page body</p></AppShell>);

    expect(await screen.findByText(shellContent.mockNotice)).toBeInTheDocument();
    expect(screen.queryByText(/still mock data/)).not.toBeInTheDocument();
  });

  it("shows the server connection in api mode and not with mock data", async () => {
    Object.assign(getServices(), { dataSource: "api", health: { isUp: async () => false } });
    renderAs("ana", <AppShell area="student"><p>page body</p></AppShell>);

    expect(await screen.findByRole("status", { name: shellContent.connection.down })).toBeInTheDocument();
    expect(screen.queryByText(shellContent.mockNotice)).not.toBeInTheDocument();
  });
});
