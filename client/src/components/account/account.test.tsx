import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { Account } from "./account";
import { accountContent as c } from "@/data/account/account-content";
import { DEMO_PASSWORD } from "@/data/user/user-data";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

async function loginAs(username: string) {
  await getServices().auth.login({ username, password: DEMO_PASSWORD });
}

describe("Account", () => {
  it("shows the profile of the signed-in user", async () => {
    renderAs("ana", <Account />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(screen.getByText("ana@students.example")).toBeInTheDocument();
    expect(screen.getByText(c.roles.STUDENT)).toBeInTheDocument();
  });

  it("validates the form before calling the service", async () => {
    renderAs("ana", <Account />);

    await userEvent.type(screen.getByLabelText(new RegExp(c.current)), DEMO_PASSWORD);
    await userEvent.type(screen.getByLabelText(new RegExp(c.next)), "short");
    await userEvent.type(screen.getByLabelText(new RegExp(c.confirmation)), "different");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText("8 to 72 characters")).toBeInTheDocument();
    expect(screen.getByText("The passwords do not match")).toBeInTheDocument();
  });

  it("shows the server message for a wrong current password", async () => {
    await loginAs("ana");
    renderAs("ana", <Account />);

    await userEvent.type(screen.getByLabelText(new RegExp(c.current)), "not-my-password");
    await userEvent.type(screen.getByLabelText(new RegExp(c.next)), "brand-new-pass");
    await userEvent.type(screen.getByLabelText(new RegExp(c.confirmation)), "brand-new-pass");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText("Current password is incorrect")).toBeInTheDocument();
  });

  it("changes the password and clears the form", async () => {
    await loginAs("ana");
    renderAs("ana", <Account />);

    await userEvent.type(screen.getByLabelText(new RegExp(c.current)), DEMO_PASSWORD);
    await userEvent.type(screen.getByLabelText(new RegExp(c.next)), "brand-new-pass");
    await userEvent.type(screen.getByLabelText(new RegExp(c.confirmation)), "brand-new-pass");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(c.success)).toBeInTheDocument();
    expect(screen.getByLabelText(new RegExp(c.current))).toHaveValue("");
    await expect(getServices().auth.login({ username: "ana", password: "brand-new-pass" })).resolves.toBeTruthy();
  });
});
