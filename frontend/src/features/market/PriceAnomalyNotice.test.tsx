import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { PriceAnomalyNotice } from "./PriceAnomalyNotice";

const anomaly = {
  itemKey: "2770",
  itemId: 2770,
  name: "Copper Ore",
  bidAnomalyType: null,
  bidPriceCopper: null,
  priceAnomalyType: "LOW_PRICE" as const,
  buyoutPriceCopper: 4_900,
  referencePriceCopper: 10_000,
  historyDays: 5,
  lowThresholdCopper: 5_000,
  highThresholdCopper: 30_000,
  historyAnomalyType: null,
  excludedHistoryPointCount: 0,
  historyAnomalyPriceCopper: null,
  historyAnomalyDay: null,
};

describe("PriceAnomalyNotice", () => {
  beforeEach(() => {
    const values = new Map<string, string>();
    vi.stubGlobal("localStorage", {
      getItem: (key: string) => values.get(key) ?? null,
      setItem: (key: string, value: string) => values.set(key, value),
      clear: () => values.clear(),
    });
  });
  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it("explains the observed price, thresholds, reference, and evidence depth", () => {
    // given
    render(<MemoryRouter><PriceAnomalyNotice realm="Test Realm" anomalyCount={1}
      insufficientHistoryItemCount={4} anomalies={[anomaly]}/></MemoryRouter>);

    // when
    const notice = screen.getByRole("region", { name: "Price anomaly review" });

    // then
    expect(notice).toHaveTextContent("7-day median reference");
    expect(notice).toHaveTextContent("5 complete history days");
    expect(notice).toHaveTextContent("low-price limit");
    expect(notice).toHaveTextContent("Insufficient history");
  });

  it("stores review status and can show or undo a reviewed anomaly", () => {
    // given
    render(<MemoryRouter><PriceAnomalyNotice realm="Test Realm" anomalyCount={1}
      insufficientHistoryItemCount={0} anomalies={[anomaly]}/></MemoryRouter>);

    // when
    fireEvent.click(screen.getByRole("button", { name: "Mark reviewed" }));

    // then
    expect(localStorage.getItem("wowflipper.price-anomalies.reviewed")).toContain("Test Realm:2770");
    expect(screen.queryByText("Copper Ore")).not.toBeInTheDocument();

    // when
    fireEvent.click(screen.getByRole("checkbox", { name: "Show reviewed (1)" }));

    // then
    expect(screen.getByText("Copper Ore")).toBeInTheDocument();
    expect(screen.getByText("Reviewed")).toBeInTheDocument();

    // when
    fireEvent.click(screen.getByRole("button", { name: "Undo review" }));

    // then
    expect(localStorage.getItem("wowflipper.price-anomalies.reviewed")).toBe("[]");
  });
});
