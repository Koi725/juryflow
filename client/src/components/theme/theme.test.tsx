import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { ThemeProvider, ThemeToggle, useTheme } from "./theme";
import { themeContent as c } from "@/data/theme/theme-content";
import { mockMatchMedia } from "@/test-utils/match-media";

function Probe() {
  const { choice, resolved } = useTheme();
  return <p data-testid="probe">{choice}/{resolved}</p>;
}

const renderTheme = () =>
  render(
    <ThemeProvider>
      <ThemeToggle />
      <Probe />
    </ThemeProvider>,
  );

describe("theme", () => {
  it("follows the system preference by default, without writing a theme on the page", async () => {
    mockMatchMedia({ dark: true });
    renderTheme();

    expect(await screen.findByText("system/dark")).toBeInTheDocument();
    expect(document.documentElement).not.toHaveAttribute("data-theme");
  });

  it("is light when the system is light", async () => {
    mockMatchMedia({ dark: false });
    renderTheme();

    expect(await screen.findByText("system/light")).toBeInTheDocument();
  });

  it("cycles system, light, dark and back with the toggle, and says what it does", async () => {
    renderTheme();
    const toggle = screen.getByRole("button", { name: c.switchTo(c.labels.system) });

    await userEvent.click(toggle);
    expect(screen.getByRole("button", { name: c.switchTo(c.labels.light) })).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute("data-theme", "light");

    await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.light) }));
    expect(screen.getByRole("button", { name: c.switchTo(c.labels.dark) })).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute("data-theme", "dark");

    await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.dark) }));
    expect(screen.getByRole("button", { name: c.switchTo(c.labels.system) })).toBeInTheDocument();
    expect(document.documentElement).not.toHaveAttribute("data-theme");
  });

  it("remembers the choice and applies it on the next visit", async () => {
    const first = renderTheme();
    await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.system) }));
    await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.light) }));
    expect(window.localStorage.getItem(c.storageKey)).toBe("dark");
    first.unmount();

    renderTheme();
    expect(await screen.findByText("dark/dark")).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute("data-theme", "dark");
  });

  it("forgets the choice when it goes back to the system", async () => {
    window.localStorage.setItem(c.storageKey, "light");
    renderTheme();
    expect(await screen.findByText("light/light")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.light) }));
    await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.dark) }));

    expect(window.localStorage.getItem(c.storageKey)).toBeNull();
  });

  it("renders nothing for the toggle outside a provider", () => {
    render(<ThemeToggle />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  it("keeps working when storage is blocked", async () => {
    const original = Storage.prototype.setItem;
    Storage.prototype.setItem = () => {
      throw new Error("blocked");
    };
    try {
      renderTheme();
      await act(async () => {
        await userEvent.click(screen.getByRole("button", { name: c.switchTo(c.labels.system) }));
      });
      expect(document.documentElement).toHaveAttribute("data-theme", "light");
    } finally {
      Storage.prototype.setItem = original;
    }
  });
});
