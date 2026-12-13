"use client";

import { AnimatePresence, motion } from "motion/react";
import { useEffect, useState } from "react";
import { splashContent as c } from "@/data/splash/splash-content";
import { BrandMark } from "./brand-mark";

/** Shown when the app starts and fades away once the page is ready (and after a short minimum, so it never flashes). */
export function Splash() {
  const [visible, setVisible] = useState(true);

  useEffect(() => {
    const timer = setTimeout(() => setVisible(false), c.minimumMs);
    return () => clearTimeout(timer);
  }, []);

  return (
    <AnimatePresence>
      {visible && (
        <motion.div className="splash" role="status" aria-label={c.loading} initial={{ opacity: 1 }} exit={{ opacity: 0, transition: { duration: 0.45, ease: "easeOut" } }}>
          <div className="splash__mesh" aria-hidden="true" />
          <motion.div className="splash__content" initial={{ opacity: 0, y: 14, scale: 0.96 }} animate={{ opacity: 1, y: 0, scale: 1 }} transition={{ duration: 0.5, ease: [0.22, 1, 0.36, 1] }}>
            <BrandMark size={72} />
            <p className="splash__name">{c.name}</p>
            <p className="splash__tagline">{c.tagline}</p>
            <div className="splash__bar" aria-hidden="true">
              <span />
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
