import { fireEvent, render, screen } from "@testing-library/react";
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

  it("expands a base item into variant-specific prices and detail links", () => {
    render(<MemoryRouter><MarketTable items={[]} groups={[{
      itemId: 19019,
      name: "Thunderfury",
      classId: 2,
      className: "Weapons",
      subclassId: 7,
      subclassName: "Swords",
      quality: 4,
      lowestPriceCopper: 125_500,
      availableQuantity: 5,
      variants: [
        { itemKey: "g:19019:45", itemId: 19019, name: "Thunderfury of the Bear", classId: 2, className: "Weapons", subclassId: 7, subclassName: "Swords", quality: 4, unitPriceCopper: 125_500, availableQuantity: 2, scannedAt: "2026-12-06T12:00:00Z" },
        { itemKey: "g:19019:46", itemId: 19019, name: "Thunderfury of the Tiger", classId: 2, className: "Weapons", subclassId: 7, subclassName: "Swords", quality: 4, unitPriceCopper: 130_000, availableQuantity: 3, scannedAt: "2026-12-06T12:00:00Z" },
      ],
    }]} /></MemoryRouter>);

    expect(screen.getByText("5")).toBeInTheDocument();
    const expand = screen.getByRole("button", { name: "Show 2 variants for Thunderfury" });
    fireEvent.click(expand);

    expect(screen.getByRole("link", { name: /g:19019:45/ })).toHaveAttribute("href", "/items/g%3A19019%3A45");
    expect(screen.getByRole("link", { name: /g:19019:46/ })).toHaveAttribute("href", "/items/g%3A19019%3A46");
    expect(screen.getByText("13 g 0 s 0 k")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Hide 2 variants for Thunderfury" })).toHaveAttribute("aria-expanded", "true");
  });
});
