import type { ReactNode } from "react";
import type { IllustrationName } from "@/types/ui/ui-types";

/** Original abstract illustrations for empty states: soft shapes, a card and one accent detail. Colours come from the tokens. */
const ART: Record<IllustrationName, ReactNode> = {
  inbox: (
    <>
      <rect className="ill__card" x="34" y="30" width="92" height="64" rx="12" />
      <path className="ill__line" d="M34 66h26l8 12h24l8-12h26" />
      <rect className="ill__accent" x="58" y="40" width="44" height="8" rx="4" />
      <rect className="ill__soft-strong" x="66" y="54" width="28" height="6" rx="3" />
    </>
  ),
  document: (
    <>
      <rect className="ill__card" x="48" y="20" width="64" height="82" rx="10" />
      <rect className="ill__accent" x="60" y="34" width="26" height="7" rx="3.5" />
      <rect className="ill__soft-strong" x="60" y="50" width="40" height="5" rx="2.5" />
      <rect className="ill__soft-strong" x="60" y="62" width="34" height="5" rx="2.5" />
      <rect className="ill__soft-strong" x="60" y="74" width="40" height="5" rx="2.5" />
      <circle className="ill__accent" cx="112" cy="92" r="14" />
      <path className="ill__tick" d="M105 92l5 5 9-10" />
    </>
  ),
  calendar: (
    <>
      <rect className="ill__card" x="34" y="30" width="92" height="72" rx="12" />
      <path className="ill__accent-fill" d="M34 42a12 12 0 0 1 12-12h68a12 12 0 0 1 12 12v10H34z" />
      <rect className="ill__ink" x="52" y="22" width="6" height="16" rx="3" />
      <rect className="ill__ink" x="102" y="22" width="6" height="16" rx="3" />
      <rect className="ill__soft-strong" x="48" y="64" width="16" height="12" rx="4" />
      <rect className="ill__accent" x="72" y="64" width="16" height="12" rx="4" />
      <rect className="ill__soft-strong" x="96" y="64" width="16" height="12" rx="4" />
      <rect className="ill__soft-strong" x="48" y="82" width="16" height="12" rx="4" />
    </>
  ),
  people: (
    <>
      <circle className="ill__soft-strong" cx="58" cy="52" r="14" />
      <path className="ill__soft-strong" d="M32 98c0-16 11-26 26-26s26 10 26 26z" />
      <circle className="ill__accent" cx="100" cy="48" r="16" />
      <path className="ill__accent" d="M70 100c0-18 13-30 30-30s30 12 30 30z" />
      <circle className="ill__card-dot" cx="100" cy="48" r="5" />
    </>
  ),
  chart: (
    <>
      <rect className="ill__card" x="30" y="24" width="100" height="78" rx="12" />
      <rect className="ill__soft-strong" x="46" y="70" width="14" height="22" rx="4" />
      <rect className="ill__accent" x="68" y="52" width="14" height="40" rx="4" />
      <rect className="ill__soft-strong" x="90" y="62" width="14" height="30" rx="4" />
      <path className="ill__line" d="M44 44c14 4 22-6 38-6s22 4 36-4" />
    </>
  ),
  gavel: (
    <>
      <rect className="ill__ink" x="38" y="86" width="84" height="10" rx="5" />
      <rect className="ill__accent" x="58" y="30" width="44" height="22" rx="8" transform="rotate(-30 80 41)" />
      <rect className="ill__soft-strong" x="76" y="46" width="10" height="42" rx="5" transform="rotate(-30 81 67)" />
      <circle className="ill__card-dot" cx="118" cy="40" r="4" />
      <circle className="ill__card-dot" cx="130" cy="52" r="3" />
    </>
  ),
  shield: (
    <>
      <path className="ill__card" d="M80 18l38 14v28c0 24-16 40-38 48-22-8-38-24-38-48V32z" />
      <path className="ill__accent-soft" d="M80 30l26 10v20c0 17-11 28-26 34-15-6-26-17-26-34V40z" />
      <path className="ill__tick ill__tick--ink" d="M68 62l9 9 16-18" />
    </>
  ),
  lock: (
    <>
      <path className="ill__line ill__line--thick" d="M60 56V44a20 20 0 0 1 40 0v12" />
      <rect className="ill__card" x="44" y="54" width="72" height="50" rx="12" />
      <circle className="ill__accent" cx="80" cy="76" r="7" />
      <rect className="ill__accent" x="77" y="78" width="6" height="14" rx="3" />
    </>
  ),
};

export function Illustration({ name }: { name: IllustrationName }) {
  return (
    <svg className="illustration" viewBox="0 0 160 120" role="presentation" aria-hidden="true" focusable="false">
      <ellipse className="ill__bg" cx="80" cy="62" rx="66" ry="50" />
      <circle className="ill__spark" cx="26" cy="30" r="4" />
      <circle className="ill__spark ill__spark--accent" cx="136" cy="22" r="3" />
      <rect className="ill__spark" x="136" y="92" width="9" height="9" rx="2" transform="rotate(20 140 96)" />
      {ART[name]}
    </svg>
  );
}
