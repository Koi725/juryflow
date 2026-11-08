"use client";

import { Monitor, Moon, Sun } from "lucide-react";
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { themeContent as c } from "@/data/theme/theme-content";
import type { ResolvedTheme, ThemeChoice } from "@/types/theme/theme-types";

type ThemeContextValue = {
  choice: ThemeChoice;
  resolved: ResolvedTheme;
  setChoice: (choice: ThemeChoice) => void;
  /** system -> light -> dark -> system */
  cycle: () => void;
};

const ThemeContext = createContext<ThemeContextValue | null>(null);
const ORDER: ThemeChoice[] = ["system", "light", "dark"];

function readChoice(): ThemeChoice {
  try {
    const stored = window.localStorage.getItem(c.storageKey);
    return stored === "light" || stored === "dark" ? stored : "system";
  } catch {
    return "system";
  }
}

function systemPrefersDark(): boolean {
  return typeof window !== "undefined" && typeof window.matchMedia === "function" && window.matchMedia("(prefers-color-scheme: dark)").matches;
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const [choice, setChoiceState] = useState<ThemeChoice>("system");
  const [systemDark, setSystemDark] = useState(false);

  useEffect(() => {
    setChoiceState(readChoice());
    setSystemDark(systemPrefersDark());
    if (typeof window.matchMedia !== "function") return;
    const query = window.matchMedia("(prefers-color-scheme: dark)");
    const onChange = (event: MediaQueryListEvent) => setSystemDark(event.matches);
    query.addEventListener?.("change", onChange);
    return () => query.removeEventListener?.("change", onChange);
  }, []);

  const resolved: ResolvedTheme = choice === "system" ? (systemDark ? "dark" : "light") : choice;

  // The stylesheet follows the system by itself while nothing is chosen; a choice is written on <html>.
  useEffect(() => {
    const root = document.documentElement;
    if (choice === "system") root.removeAttribute("data-theme");
    else root.setAttribute("data-theme", choice);
  }, [choice]);

  const setChoice = useCallback((next: ThemeChoice) => {
    setChoiceState(next);
    try {
      if (next === "system") window.localStorage.removeItem(c.storageKey);
      else window.localStorage.setItem(c.storageKey, next);
    } catch {
      // Private mode or blocked storage: the choice still applies for this session.
    }
  }, []);

  const cycle = useCallback(() => setChoice(ORDER[(ORDER.indexOf(choice) + 1) % ORDER.length]), [choice, setChoice]);
  const value = useMemo(() => ({ choice, resolved, setChoice, cycle }), [choice, resolved, setChoice, cycle]);
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}

/** The theme API, or null outside a ThemeProvider. */
export function useOptionalTheme(): ThemeContextValue | null {
  return useContext(ThemeContext);
}

export function useTheme(): ThemeContextValue {
  const value = useContext(ThemeContext);
  if (!value) throw new Error("useTheme must be used inside ThemeProvider");
  return value;
}

const ICONS = { system: Monitor, light: Sun, dark: Moon } as const;

/** The top-bar button: shows the current choice and cycles system, light, dark. */
export function ThemeToggle() {
  const theme = useOptionalTheme();
  if (!theme) return null;
  const { choice, cycle } = theme;
  const Icon = ICONS[choice];
  const label = c.switchTo(c.labels[choice]);
  return (
    <button type="button" className="icon-btn" onClick={cycle} aria-label={label} title={label} data-tour="theme">
      <Icon size={18} aria-hidden="true" />
    </button>
  );
}
