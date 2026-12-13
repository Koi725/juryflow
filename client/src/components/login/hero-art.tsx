"use client";

import { motion, useReducedMotion } from "motion/react";

const PATHS = [
  "M-20 70 C 90 60, 120 150, 230 168 S 370 150, 430 190",
  "M-20 250 C 80 260, 140 200, 230 196 S 360 232, 430 190",
  "M70 -20 C 120 80, 170 120, 230 150 S 330 170, 430 190",
];

/** An original abstract illustration: three lines (the jury) converging on one point (the decision), with floating cards. */
export function HeroArt() {
  const reduced = useReducedMotion();
  return (
    <svg className="hero-art" viewBox="0 0 420 320" role="presentation" aria-hidden="true" focusable="false">
      <defs>
        <linearGradient id="hero-line" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" className="hero-art__stop-a" />
          <stop offset="1" className="hero-art__stop-b" />
        </linearGradient>
      </defs>
      {PATHS.map((d, index) => (
        <motion.path
          key={d}
          d={d}
          className="hero-art__line"
          stroke="url(#hero-line)"
          initial={reduced ? false : { pathLength: 0, opacity: 0 }}
          animate={{ pathLength: 1, opacity: 1 }}
          transition={{ duration: 1.6, delay: 0.3 + index * 0.25, ease: "easeInOut" }}
        />
      ))}
      <g className="hero-art__card hero-art__card--a">
        <rect x="36" y="196" width="104" height="58" rx="12" />
        <rect className="hero-art__bar" x="50" y="212" width="46" height="7" rx="3.5" />
        <rect className="hero-art__bar hero-art__bar--soft" x="50" y="228" width="72" height="6" rx="3" />
      </g>
      <g className="hero-art__card hero-art__card--b">
        <rect x="262" y="56" width="112" height="62" rx="12" />
        <circle className="hero-art__dot" cx="282" cy="78" r="7" />
        <rect className="hero-art__bar hero-art__bar--soft" x="298" y="72" width="60" height="6" rx="3" />
        <rect className="hero-art__bar hero-art__bar--soft" x="282" y="94" width="76" height="6" rx="3" />
      </g>
      <g className="hero-art__node">
        <circle className="hero-art__halo" cx="230" cy="168" r="30" />
        <circle className="hero-art__halo hero-art__halo--inner" cx="230" cy="168" r="20" />
        <circle className="hero-art__core" cx="230" cy="168" r="12" />
        <path className="hero-art__tick" d="M224 168l4.5 4.5 8.5-9.5" />
      </g>
    </svg>
  );
}
