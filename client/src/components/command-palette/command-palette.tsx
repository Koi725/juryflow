"use client";

import { CornerDownLeft, Search } from "lucide-react";
import { useEffect, useId, useMemo, useState } from "react";
import { Overlay } from "@/components/ui";
import { commandPaletteContent as c } from "@/data/command-palette/command-palette-content";
import type { PaletteCommand } from "@/types/command-palette/command-palette-types";

export function filterCommands(commands: PaletteCommand[], query: string): PaletteCommand[] {
  const words = query.toLowerCase().split(/\s+/).filter(Boolean);
  if (words.length === 0) return commands;
  return commands.filter((command) => {
    const haystack = `${command.label} ${command.group} ${command.keywords ?? ""}`.toLowerCase();
    return words.every((word) => haystack.includes(word));
  });
}

/** Cmd/Ctrl+K: jump to any screen the role can open, or run an action, by typing a few letters. */
export function CommandPalette({ open, onClose, commands }: { open: boolean; onClose: () => void; commands: PaletteCommand[] }) {
  const listId = useId();
  const [query, setQuery] = useState("");
  const [active, setActive] = useState(0);
  const results = useMemo(() => filterCommands(commands, query), [commands, query]);

  useEffect(() => {
    if (open) {
      setQuery("");
      setActive(0);
    }
  }, [open]);

  useEffect(() => setActive(0), [query]);

  const run = (command: PaletteCommand | undefined) => {
    if (!command) return;
    onClose();
    command.run();
  };

  const optionId = (index: number) => `${listId}-${index}`;
  let lastGroup = "";

  return (
    <Overlay open={open} onClose={onClose} label={c.label} variant="palette" hideClose>
      <div className="palette">
        <div className="palette__search">
          <Search size={18} aria-hidden="true" />
          <input
            data-autofocus
            className="palette__input"
            role="combobox"
            aria-expanded="true"
            aria-controls={listId}
            aria-activedescendant={results.length > 0 ? optionId(active) : undefined}
            aria-label={c.inputLabel}
            placeholder={c.placeholder}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "ArrowDown") {
                event.preventDefault();
                setActive((index) => Math.min(index + 1, results.length - 1));
              } else if (event.key === "ArrowUp") {
                event.preventDefault();
                setActive((index) => Math.max(index - 1, 0));
              } else if (event.key === "Enter") {
                event.preventDefault();
                run(results[active]);
              }
            }}
          />
        </div>
        <p className="sr-only" role="status">
          {c.results(results.length)}
        </p>
        <ul id={listId} className="palette__list" role="listbox" aria-label={c.label}>
          {results.length === 0 && <li className="palette__empty">{c.empty}</li>}
          {results.map((command, index) => {
            const heading = command.group !== lastGroup ? command.group : null;
            lastGroup = command.group;
            return (
              <li key={command.id} role="presentation">
                {heading && <p className="palette__group">{heading}</p>}
                <div
                  id={optionId(index)}
                  role="option"
                  aria-selected={index === active}
                  className={index === active ? "palette__option palette__option--active" : "palette__option"}
                  onMouseMove={() => setActive(index)}
                  onClick={() => run(command)}
                >
                  <span>{command.label}</span>
                  {index === active && <CornerDownLeft size={14} aria-hidden="true" />}
                </div>
              </li>
            );
          })}
        </ul>
        <p className="palette__footer">{c.hints}</p>
      </div>
    </Overlay>
  );
}
