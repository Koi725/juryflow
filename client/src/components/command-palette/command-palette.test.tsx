import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { CommandPalette, filterCommands } from "./command-palette";
import { commandPaletteContent as c } from "@/data/command-palette/command-palette-content";
import type { PaletteCommand } from "@/types/command-palette/command-palette-types";

const commands = (run = vi.fn()): PaletteCommand[] => [
  { id: "a", label: "Dashboard", group: "Projects", run },
  { id: "b", label: "Proposal review", group: "Projects", run },
  { id: "c", label: "Grading sheet", group: "Defences", keywords: "scores marks", run },
  { id: "d", label: "Sign out", group: "Actions", keywords: "log out", run },
];

describe("filterCommands", () => {
  it("matches every word, in the label, the group or the keywords, ignoring case", () => {
    expect(filterCommands(commands(), "").length).toBe(4);
    expect(filterCommands(commands(), "REVIEW").map((x) => x.id)).toEqual(["b"]);
    expect(filterCommands(commands(), "proj dash").map((x) => x.id)).toEqual(["a"]);
    expect(filterCommands(commands(), "marks").map((x) => x.id)).toEqual(["c"]);
    expect(filterCommands(commands(), "log out").map((x) => x.id)).toEqual(["d"]);
    expect(filterCommands(commands(), "zzz")).toEqual([]);
  });
});

describe("CommandPalette", () => {
  it("opens as a labelled dialog with a focused search box and the commands grouped", async () => {
    render(<CommandPalette open onClose={() => undefined} commands={commands()} />);

    expect(await screen.findByRole("dialog", { name: c.label })).toBeInTheDocument();
    const input = screen.getByRole("combobox", { name: c.inputLabel });
    await waitFor(() => expect(input).toHaveFocus());
    expect(screen.getAllByRole("option")).toHaveLength(4);
    expect(screen.getByText("Defences")).toBeInTheDocument();
  });

  it("narrows the list as you type and says how many results there are", async () => {
    render(<CommandPalette open onClose={() => undefined} commands={commands()} />);

    await userEvent.type(await screen.findByRole("combobox"), "grad");

    expect(screen.getAllByRole("option")).toHaveLength(1);
    expect(screen.getByRole("option")).toHaveTextContent("Grading sheet");
    expect(screen.getByText(c.results(1))).toBeInTheDocument();
  });

  it("says when nothing matches", async () => {
    render(<CommandPalette open onClose={() => undefined} commands={commands()} />);

    await userEvent.type(await screen.findByRole("combobox"), "nothing like this");

    expect(screen.getByText(c.empty)).toBeInTheDocument();
    expect(screen.queryByRole("option")).not.toBeInTheDocument();
  });

  it("moves with the arrow keys and runs the chosen command with Enter, closing first", async () => {
    const run = vi.fn();
    const onClose = vi.fn();
    render(<CommandPalette open onClose={onClose} commands={commands(run)} />);
    const input = await screen.findByRole("combobox");
    expect(screen.getAllByRole("option")[0]).toHaveAttribute("aria-selected", "true");

    await userEvent.type(input, "{ArrowDown}{ArrowDown}");
    expect(screen.getAllByRole("option")[2]).toHaveAttribute("aria-selected", "true");
    expect(input).toHaveAttribute("aria-activedescendant", screen.getAllByRole("option")[2].id);
    await userEvent.type(input, "{ArrowUp}");
    expect(screen.getAllByRole("option")[1]).toHaveAttribute("aria-selected", "true");

    await userEvent.type(input, "{Enter}");
    expect(onClose).toHaveBeenCalled();
    expect(run).toHaveBeenCalledOnce();
  });

  it("runs a command when it is clicked", async () => {
    const run = vi.fn();
    render(<CommandPalette open onClose={() => undefined} commands={commands(run)} />);

    await userEvent.click(await screen.findByRole("option", { name: /Sign out/ }));

    expect(run).toHaveBeenCalledOnce();
  });

  it("closes with Escape and starts empty every time it opens", async () => {
    const onClose = vi.fn();
    const { rerender } = render(<CommandPalette open onClose={onClose} commands={commands()} />);
    await userEvent.type(await screen.findByRole("combobox"), "abc");

    await userEvent.keyboard("{Escape}");
    expect(onClose).toHaveBeenCalled();

    rerender(<CommandPalette open={false} onClose={onClose} commands={commands()} />);
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    rerender(<CommandPalette open onClose={onClose} commands={commands()} />);
    expect(await screen.findByRole("combobox")).toHaveValue("");
  });
});
