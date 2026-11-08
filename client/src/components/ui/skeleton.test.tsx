import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Loading } from "./ui";
import { uiContent } from "@/data/ui/ui-content";
import type { SkeletonVariant } from "@/types/ui/ui-types";

describe("skeleton loading state", () => {
  it.each<SkeletonVariant>(["page", "table", "cards", "form", "detail"])("the %s skeleton is announced as busy and shows placeholders", (variant) => {
    const { container } = render(<Loading variant={variant} />);

    const status = screen.getByRole("status");
    expect(status).toHaveAttribute("aria-busy", "true");
    expect(status).toHaveTextContent(uiContent.loading);
    expect(container.querySelectorAll(".skeleton").length).toBeGreaterThan(3);
    // The placeholders are decoration: assistive technology only hears "Loading...".
    expect(container.querySelector(".skeleton-page")).toHaveAttribute("aria-hidden", "true");
  });

  it("the card skeleton has KPI placeholders, the table skeleton has rows", () => {
    const cards = render(<Loading variant="cards" />);
    expect(cards.container.querySelectorAll(".skeleton-kpi")).toHaveLength(3);
    cards.unmount();

    const table = render(<Loading variant="table" />);
    expect(table.container.querySelectorAll(".skeleton-table__row").length).toBeGreaterThanOrEqual(5);
  });
});
