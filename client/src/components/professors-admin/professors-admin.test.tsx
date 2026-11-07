import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { ProfessorsAdmin } from "./professors-admin";
import { professorsAdminContent as c } from "@/data/professors-admin/professors-admin-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const row = (name: string) => within(screen.getByRole("row", { name: new RegExp(name) }));

describe("ProfessorsAdmin", () => {
  it("lists every professor with their role", async () => {
    renderAs("marta", <ProfessorsAdmin />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByRole("row", { name: /Carlos Mendes/ })).toHaveTextContent(c.roles.professor);
    expect(screen.getByRole("row", { name: /Marta Costa/ })).toHaveTextContent(c.roles.admin);
  });

  it("does not offer to remove your own administrator rights", async () => {
    renderAs("marta", <ProfessorsAdmin />);
    await screen.findByRole("row", { name: /Marta Costa/ });

    expect(row("Marta Costa").getByText(c.you)).toBeInTheDocument();
    expect(row("Marta Costa").queryByRole("button")).not.toBeInTheDocument();
  });

  it("grants and revokes administrator rights", async () => {
    renderAs("marta", <ProfessorsAdmin />);
    await screen.findByRole("row", { name: /Carlos Mendes/ });

    await userEvent.click(row("Carlos Mendes").getByRole("button", { name: c.grantAdmin }));
    expect(await screen.findByText(c.granted("Carlos Mendes"))).toBeInTheDocument();
    expect(row("Carlos Mendes").getByRole("button", { name: c.revokeAdmin })).toBeInTheDocument();

    await userEvent.click(row("Carlos Mendes").getByRole("button", { name: c.revokeAdmin }));
    expect(await screen.findByText(c.revoked("Carlos Mendes"))).toBeInTheDocument();
  });

  it("validates the form, then creates a professor who appears in the list", async () => {
    renderAs("marta", <ProfessorsAdmin />);
    await screen.findByRole("row", { name: /Carlos Mendes/ });

    await userEvent.click(screen.getByRole("button", { name: c.create }));
    expect(await screen.findByText("Enter a valid email address")).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.fullName)), "Nina Prof");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.email)), "nina@university.example");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.username)), "nina");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.password)), "long-enough-1");
    await userEvent.click(screen.getByLabelText(c.fields.admin));
    await userEvent.click(screen.getByRole("button", { name: c.create }));

    expect(await screen.findByText(c.created("Nina Prof"))).toBeInTheDocument();
    expect(await screen.findByRole("row", { name: /Nina Prof/ })).toHaveTextContent(c.roles.admin);
  });

  it("shows the server's message when the username is taken", async () => {
    renderAs("marta", <ProfessorsAdmin />);
    await screen.findByRole("row", { name: /Carlos Mendes/ });
    vi.spyOn(getServices().users, "createProfessor").mockRejectedValue(Object.assign(new Error("Username already taken"), { name: "ConflictError" }));

    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.fullName)), "Nina Prof");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.email)), "nina@university.example");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.username)), "nina");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.password)), "long-enough-1");
    await userEvent.click(screen.getByRole("button", { name: c.create }));

    expect(await screen.findByText("Username already taken")).toBeInTheDocument();
  });
});
