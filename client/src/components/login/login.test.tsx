import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { AuthProvider } from "@/components/auth";
import { Login } from "./login";
import { demoAccounts } from "@/data/auth/auth-content";
import { loginContent as c } from "@/data/login/login-content";
import { routes } from "@/data/app-shell/routes";
import { routerMock } from "@/test-utils/navigation-mock";
import { getServices } from "@/services";
import { TooManyAttemptsError } from "@/services/common/service-errors";

const renderLogin = () => render(<AuthProvider><Login /></AuthProvider>);

describe("Login", () => {
  it("renders the form and the demo accounts", async () => {
    renderLogin();

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(screen.getByLabelText(c.usernameLabel)).toBeInTheDocument();
    for (const account of demoAccounts) {
      expect(screen.getByRole("button", { name: new RegExp(account.description) })).toBeInTheDocument();
    }
  });

  it("validates blank fields on the client", async () => {
    renderLogin();

    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText("Username is required")).toBeInTheDocument();
    expect(screen.getByText("Password is required")).toBeInTheDocument();
    expect(routerMock.replace).not.toHaveBeenCalled();
  });

  it("shows the server message for wrong credentials", async () => {
    renderLogin();

    await userEvent.type(screen.getByLabelText(c.usernameLabel), "ana");
    await userEvent.type(screen.getByLabelText(c.passwordLabel), "wrong");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText("Invalid username or password")).toBeInTheDocument();
  });

  it("fills the form from a demo account and opens the right dashboard", async () => {
    renderLogin();

    await userEvent.click(screen.getByRole("button", { name: /Marta Costa/ }));
    expect(screen.getByLabelText(c.usernameLabel)).toHaveValue("marta");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    await waitFor(() => expect(routerMock.replace).toHaveBeenCalledWith(routes.professorDashboard));
  });

  it("sends students to the student dashboard", async () => {
    renderLogin();

    await userEvent.click(screen.getByRole("button", { name: /Ana Silva/ }));
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    await waitFor(() => expect(routerMock.replace).toHaveBeenCalledWith(routes.studentDashboard));
  });

  it("explains a lockout with the Retry-After time and waits before another attempt", async () => {
    vi.spyOn(getServices().auth, "login").mockRejectedValue(new TooManyAttemptsError("Too many failed sign-in attempts", 90));
    renderLogin();

    await userEvent.type(screen.getByLabelText(c.usernameLabel), "ana");
    await userEvent.type(screen.getByLabelText(c.passwordLabel), "wrong-password");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(/Too many failed sign-in attempts. Try again in 2 minutes./)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: c.waitFor(90) })).toBeDisabled();
  });
});
