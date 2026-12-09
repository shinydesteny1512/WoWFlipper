import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { PriceHistoryChart } from "./PriceHistoryChart";

describe("PriceHistoryChart", () => {
  it("explains when history is unavailable", () => {
    render(<PriceHistoryChart points={[]} />);
    expect(screen.getByText("No price history is available for this item yet.")).toBeInTheDocument();
  });

  it("shows date labels and gold, silver, and copper values on keyboard hover", () => {
    render(<PriceHistoryChart points={[{
      day: "2026-12-01", minPriceCopper: 9_500, maxPriceCopper: 11_000, availableQuantity: 20,
    }]} />);

    const chart = screen.getByRole("group", { name: /Interactive item price history/ });
    expect(screen.getByText("Dec 1")).toBeInTheDocument();

    fireEvent.keyDown(chart, { key: "Home" });

    expect(screen.getByRole("status")).toHaveTextContent("Tue, Dec 1, 2026");
    expect(screen.getByRole("status")).toHaveTextContent("Low 95s 0c");
    expect(screen.getByRole("status")).toHaveTextContent("High 1g 10s 0c");
    expect(screen.getByRole("status")).toHaveTextContent("Available 20");
  });
});
