"use client";

import { BookOpen, Compass } from "lucide-react";
import { Button, Overlay } from "@/components/ui";
import { glossary, helpContent as c, helpScreens } from "@/data/help/help-content";

const normalise = (path: string) => (path.length > 1 ? path.replace(/\/$/, "") : path);

export function helpFor(pathname: string) {
  const path = normalise(pathname);
  const match = Object.entries(helpScreens).find(([route]) => normalise(route) === path);
  return match ? match[1] : c.fallback;
}

/** A side panel that explains the current screen (purpose, who uses it, steps) and lists the key terms. */
export function HelpPanel({ open, onClose, pathname, onTour }: { open: boolean; onClose: () => void; pathname: string; onTour: () => void }) {
  const screen = helpFor(pathname);
  return (
    <Overlay open={open} onClose={onClose} label={c.panel} variant="drawer">
      <div className="help">
        <header className="help__header">
          <BookOpen size={20} aria-hidden="true" />
          <div>
            <p className="help__eyebrow">{c.aboutHeading}</p>
            <h2 className="help__title">{screen.title}</h2>
          </div>
        </header>
        <div className="help__body">
          <p className="help__purpose">{screen.purpose}</p>
          <section aria-labelledby="help-who">
            <h3 id="help-who" className="help__heading">{c.whoHeading}</h3>
            <p>{screen.who}</p>
          </section>
          <section aria-labelledby="help-steps">
            <h3 id="help-steps" className="help__heading">{c.stepsHeading}</h3>
            <ol className="help__steps">
              {screen.steps.map((step) => (
                <li key={step}>{step}</li>
              ))}
            </ol>
          </section>
          <section aria-labelledby="help-glossary">
            <h3 id="help-glossary" className="help__heading">{c.glossaryHeading}</h3>
            <dl className="help__glossary">
              {glossary.map((entry) => (
                <div key={entry.term}>
                  <dt>{entry.term}</dt>
                  <dd>{entry.definition}</dd>
                </div>
              ))}
            </dl>
          </section>
          <section aria-labelledby="help-keys">
            <h3 id="help-keys" className="help__heading">{c.shortcutsHeading}</h3>
            <ul className="help__keys">
              {c.shortcuts.map(([keys, what]) => (
                <li key={keys}>
                  <kbd>{keys}</kbd> <span>{what}</span>
                </li>
              ))}
            </ul>
          </section>
        </div>
        <footer className="help__footer">
          <Button variant="secondary" onClick={onTour}>
            <Compass size={16} aria-hidden="true" />
            {c.restartTour}
          </Button>
        </footer>
      </div>
    </Overlay>
  );
}
