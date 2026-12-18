import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, describe, expect, it, vi } from "vitest";
import { api } from "../../api/client";
import { BudgetPlanner, parseGoldBudget } from "./BudgetPlanner";

describe("BudgetPlanner", () => {
  afterEach(() => {
    cleanup();
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it("converts decimal gold to copper, remembers it, and renders recommendations", async () => {
    // given
    const user = userEvent.setup();
    const budgetPlan = vi.spyOn(api, "budgetPlan").mockResolvedValue({
      budgetCopper: 1_234_500,
      investedCopper: 800_000,
      remainingCopper: 434_500,
      expectedProfitCopper: 120_000,
      stale: false,
      listingPricesAvailable: true,
      searchLimited: false,
      candidatesConsidered: 2,
      auctionHouseCut: 0.05,
      minimumRoi: 0.1,
      recommendations: [{
        itemKey: "g:2770:123",
        itemId: 2770,
        name: "Copper Ore",
        quality: 1,
        iconFileId: 12345,
        buyoutPriceCopper: 800_000,
        quantityAtPrice: 3,
        referencePriceCopper: 1_000_000,
        netSellPriceCopper: 950_000,
        expectedProfitCopper: 150_000,
        roi: 0.1875,
        historyDays: 7,
      }],
    });
    const { container } = render(<MemoryRouter><BudgetPlanner/></MemoryRouter>);

    // when
    await user.type(screen.getByLabelText("Gold available for flipping"), "123.45");
    await user.click(screen.getByRole("button", { name: "Build plan" }));

    // then
    await waitFor(() => expect(budgetPlan).toHaveBeenCalledWith(1_234_500));
    expect(localStorage.getItem("wowflipper.flipBudgetGold")).toBe("123.45");
    expect(await screen.findByRole("link", { name: "Copper Ore" })).toHaveAttribute("href", "/items/g%3A2770%3A123");
    expect(container.querySelector(".item-icon img")).toHaveAttribute("src", "/api/item-icons/2770");
    expect(screen.getByText("One unit per variant")).toBeInTheDocument();
    expect(screen.getByText("12 g 0 s 0 k")).toBeInTheDocument();
  });

  it("rejects unsupported gold precision before calling the API", async () => {
    // given
    const user = userEvent.setup();
    const budgetPlan = vi.spyOn(api, "budgetPlan");
    render(<MemoryRouter><BudgetPlanner/></MemoryRouter>);

    // when
    await user.type(screen.getByLabelText("Gold available for flipping"), "1.234");
    await user.click(screen.getByRole("button", { name: "Build plan" }));

    // then
    expect(await screen.findByRole("alert")).toHaveTextContent("up to two decimal places");
    expect(budgetPlan).not.toHaveBeenCalled();
  });

  it("explains how to enable listing-level scan data", async () => {
    // given
    const user = userEvent.setup();
    vi.spyOn(api, "budgetPlan").mockResolvedValue({
      budgetCopper: 2_500_000,
      investedCopper: 0,
      remainingCopper: 2_500_000,
      expectedProfitCopper: 0,
      stale: false,
      listingPricesAvailable: false,
      searchLimited: false,
      candidatesConsidered: 0,
      auctionHouseCut: 0.05,
      minimumRoi: 0.1,
      recommendations: [],
    });
    render(<MemoryRouter><BudgetPlanner/></MemoryRouter>);

    // when
    await user.type(screen.getByLabelText("Gold available for flipping"), "250");
    await user.click(screen.getByRole("button", { name: "Build plan" }));

    // then
    expect(await screen.findByText(/Use alternate slower scan mode by default/)).toBeInTheDocument();
  });

  it("parses gold without floating-point rounding", () => {
    // given/when/then
    expect(parseGoldBudget("1.01")).toBe(10_100);
    expect(parseGoldBudget("1,01")).toBe(10_100);
    expect(parseGoldBudget("1.001")).toBeNull();
  });
});
