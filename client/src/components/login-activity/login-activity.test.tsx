import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { LoginActivity } from "./login-activity";
import { loginActivityContent as c } from "@/data/login-activity/login-activity-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const attempt = (n: number) => ({ username: `user${n}`, success: n % 2 === 0, address: `10.0.0.${n}`, at: `2027-05-20T08:${String(n).padStart(2, "0")}:00Z` });

describe("LoginActivity", () => {
  it("shows the attempts with their result and address", async () => {
    renderAs("marta", <LoginActivity />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByRole("row", { name: /10\.0\.0\.45.*Failed|Failed.*10\.0\.0\.45/ })).toHaveTextContent("wrong password");
    expect(screen.getByRole("row", { name: /203\.0\.113\.9/ })).toHaveTextContent("admin");
    expect(screen.getAllByText(c.success).length).toBeGreaterThan(0);
  });

  it("pages through the table", async () => {
    vi.spyOn(getServices().audit, "listLogins").mockImplementation(async (_actor, page) => ({
      items: page === 0 ? [attempt(1), attempt(2)] : [attempt(3)],
      page, size: 20, totalElements: 3, totalPages: 2,
    }));
    renderAs("marta", <LoginActivity />);

    expect(await screen.findByText("user1")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: c.previous })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: c.next }));

    expect(await screen.findByText("user3")).toBeInTheDocument();
    expect(screen.getByText(new RegExp(c.pageOf(2, 2)))).toBeInTheDocument();
    expect(screen.getByRole("button", { name: c.next })).toBeDisabled();
  });

  it("says so when nothing was recorded", async () => {
    vi.spyOn(getServices().audit, "listLogins").mockResolvedValue({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 1 });
    renderAs("marta", <LoginActivity />);

    expect(await screen.findByText(c.empty)).toBeInTheDocument();
  });

  it("shows the problem when the server refuses", async () => {
    vi.spyOn(getServices().audit, "listLogins").mockRejectedValue(new Error("Access denied"));
    renderAs("carlos", <LoginActivity />);

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
    expect(screen.getByText("Access denied")).toBeInTheDocument();
  });
});
