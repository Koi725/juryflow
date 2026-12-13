import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { afterEach, beforeEach, vi } from "vitest";
import { resetServices } from "@/services";
import { mockMatchMedia } from "@/test-utils/match-media";
import { resetNavigation } from "@/test-utils/navigation-mock";

vi.mock("next/navigation", async () => await import("@/test-utils/navigation-mock"));

beforeEach(() => {
  resetServices();
  resetNavigation();
  if (typeof window === "undefined") return; // a node-environment test file
  mockMatchMedia();
  // The first-run tour would cover the screens under test; its own tests switch it back on.
  window.localStorage.clear();
  window.localStorage.setItem("juryflow.tour.disabled", "1");
  document.documentElement.removeAttribute("data-theme");
});

afterEach(() => cleanup());
