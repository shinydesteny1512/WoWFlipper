import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import { MarketTable } from "./MarketTable";

describe("MarketTable", () => {
  it("shows item price and availability with a variant-safe detail link", () => {
    render(<MemoryRouter><MarketTable items={[{
      itemKey: "g:19019:45",
      itemId: 19019,
      name: "Thunderfury",
      classId: 2,
      className: "Weapons",
      subclassId: 7,
      subclassName: "Swords",
      quality: 4,
      unitPriceCopper: 125_500,
      availableQuantity: 2,
      scannedAt: "2026-12-06T12:00:00Z",
    }]} /></MemoryRouter>);

    const item = screen.getByRole("link", { name: /Thunderfury/ });
    expect(item).toHaveAttribute("href", "/items/g%3A19019%3A45");
    expect(screen.getByText("Thunderfury")).toHaveAttribute("data-quality", "4");
    expect(screen.getByText("12 g 55 s 0 k")).toBeInTheDocument();
    expect(screen.getByText("2")).toBeInTheDocument();
  });

  it("shows an explicit empty state", () => {
    render(<MemoryRouter><MarketTable items={[]} /></MemoryRouter>);
    expect(screen.getByText("No items found for this selection.")).toBeInTheDocument();
  });
});
