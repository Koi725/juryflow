"use client";

import { MotionConfig } from "motion/react";
import type { ReactNode } from "react";
import { AuthProvider } from "@/components/auth";
import { Splash } from "@/components/splash";
import { ThemeProvider } from "@/components/theme";
import { ToastProvider } from "@/components/toast";

/** Everything the app shares: motion that respects reduced motion, the theme, toasts, the session and the splash. */
export function Providers({ children }: { children: ReactNode }) {
  return (
    <MotionConfig reducedMotion="user">
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>{children}</AuthProvider>
          <Splash />
        </ToastProvider>
      </ThemeProvider>
    </MotionConfig>
  );
}
