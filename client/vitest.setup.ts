import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { afterEach, beforeEach, vi } from "vitest";
import { resetServices } from "@/services";
import { resetNavigation } from "@/test-utils/navigation-mock";

vi.mock("next/navigation", async () => await import("@/test-utils/navigation-mock"));

beforeEach(() => {
  resetServices();
  resetNavigation();
});

afterEach(() => cleanup());
