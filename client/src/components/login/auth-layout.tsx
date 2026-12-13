"use client";

import { motion } from "motion/react";
import type { ReactNode } from "react";
import { ThemeToggle } from "@/components/theme";
import { BrandMark } from "@/components/splash";
import { loginContent as c } from "@/data/login/login-content";
import { HeroArt } from "./hero-art";

/** The split layout of the signed-out screens: a hero on the left, the form on the right. */
export function AuthLayout({ children, brandHeading = true }: { children: ReactNode; /** The page's own heading is in the form side: then the brand is not a heading. */ brandHeading?: boolean }) {
  return (
    <div className="login">
      <section className="login__hero" aria-hidden="false">
        <div className="login__mesh" aria-hidden="true" />
        <div className="login__hero-content">
          <div className="login__brand-row">
            <BrandMark size={44} />
            {brandHeading ? <h1 className="login__brand">{c.title}</h1> : <p className="login__brand">{c.title}</p>}
          </div>
          <p className="login__tagline">{c.subtitle}</p>
          <p className="login__hero-title">{c.heroTitle}</p>
          <ul className="login__points">
            {c.heroPoints.map((point, index) => (
              <motion.li key={point} initial={{ opacity: 0, x: -12 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.5 + index * 0.12, duration: 0.45 }}>
                {point}
              </motion.li>
            ))}
          </ul>
        </div>
        <HeroArt />
      </section>
      <section className="login__side">
        <div className="login__theme">
          <ThemeToggle />
        </div>
        <motion.div className="login__side-inner" initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5, ease: [0.22, 1, 0.36, 1] }}>
          {children}
        </motion.div>
      </section>
    </div>
  );
}
