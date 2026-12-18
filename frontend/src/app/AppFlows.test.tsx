import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "../api/client";
import { appRoutes } from "./routes";
import type {
  CraftingPageData,
  FlipPage,
  MarketItem,
  SnapshotStatus,
  SnapshotSyncProgress,
  SyncResult,
} from "../types";

vi.mock("../api/client", () => ({
  api: {
    latestSnapshot: vi.fn(),
    syncSnapshot: vi.fn(),
    snapshotSyncProgress: vi.fn(),
    categories: vi.fn(),
    items: vi.fn(),
    itemGroups: vi.fn(),
    item: vi.fn(),
    history: vi.fn(),
    flips: vi.fn(),
    lowBuyoutOpportunities: vi.fn(),
    craftingProfessions: vi.fn(),
    craftingFlips: vi.fn(),
    syncCraftingCatalog: vi.fn(),
    craftingCatalogSyncStatus: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api);

const snapshot: SnapshotStatus = {
  status: "ready",
  snapshotId: "snapshot-1",
  realm: "Test Realm",
  gameBuild: "12.0.0",
  completedAt: "2026-12-17T10:00:00Z",
  importedAt: "2026-12-17T10:05:00Z",
  itemCount: 123,
  stale: false,
  priceAnomalyCount: 0,
  insufficientHistoryItemCount: 0,
};

const flipPage: FlipPage = {
  items: [],
  page: 0,
  size: 25,
  total: 0,
  totalPages: 0,
  totalExpectedProfitCopper: 0,
  includeRisky: false,
  auctionHouseCut: 0.05,
  minimumRoi: 0.1,
};

const craftingPage: CraftingPageData = {
  items: [],
  page: 0,
  size: 25,
  total: 0,
  selectedProfessions: [171],
  auctionHouseCut: 0.05,
  marketDataAt: null,
  staleAfterSeconds: 86_400,
};

function renderApp(path: string) {
  const router = createMemoryRouter(appRoutes, { initialEntries: [path] });
  return { router, ...render(<RouterProvider router={router}/>) };
}

function lastParam<T>(calls: readonly (readonly unknown[])[], index = 0): T {
  return calls[calls.length - 1]?.[index] as T;
}

beforeEach(() => {
  const storedValues = new Map<string, string>();
  vi.stubGlobal("localStorage", {
    getItem: (key: string) => storedValues.get(key) ?? null,
    setItem: (key: string, value: string) => storedValues.set(key, value),
    removeItem: (key: string) => storedValues.delete(key),
    clear: () => storedValues.clear(),
  });
  mockedApi.latestSnapshot.mockResolvedValue(snapshot);
  mockedApi.syncSnapshot.mockResolvedValue({
    status: "imported", snapshotId: "snapshot-2", realm: "Test Realm", gameBuild: "12.0.0",
    completedAt: "2026-12-17T12:00:00Z", itemCount: 123,
  });
  mockedApi.snapshotSyncProgress.mockResolvedValue({
    state: "idle", phase: "idle", message: "Ready", progressPercent: 0,
    processed: 0, total: 0, priceAnomalyCount: 0, startedAt: null, updatedAt: "2026-12-17T10:00:00Z",
  });
  mockedApi.categories.mockResolvedValue([]);
  mockedApi.items.mockResolvedValue({ items: [], page: 0, size: 25, total: 0 });
  mockedApi.itemGroups.mockResolvedValue({ groups: [], page: 0, size: 25, total: 0 });
  mockedApi.item.mockResolvedValue({
    itemKey: "g:19019:45", itemId: 19019, name: "Thunderfury", classId: 2, className: "Weapons",
    subclassId: 7, subclassName: "Swords", quality: 4, unitPriceCopper: 125_500,
    availableQuantity: 2, scannedAt: "2026-12-17T10:00:00Z",
  } satisfies MarketItem);
  mockedApi.history.mockResolvedValue([]);
  mockedApi.flips.mockResolvedValue(flipPage);
  mockedApi.lowBuyoutOpportunities.mockResolvedValue({ items: [], page: 0, size: 8, total: 0, totalPages: 0 });
  mockedApi.craftingProfessions.mockResolvedValue([{ id: 171, name: "Alchemy" }]);
  mockedApi.craftingFlips.mockResolvedValue(craftingPage);
  mockedApi.syncCraftingCatalog.mockResolvedValue({
    state: "running", message: "Syncing", processed: 0, total: 1, recipesStored: 0,
    updatedAt: "2026-12-17T10:00:00Z",
  });
  mockedApi.craftingCatalogSyncStatus.mockResolvedValue({
    state: "idle", message: "Ready", processed: 0, total: 0, recipesStored: 0,
    updatedAt: "2026-12-17T10:00:00Z",
  });
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("application routes and user flows", () => {
  it("opens the budget planner in its own navigation tab", async () => {
    const { router } = renderApp("/");
    await screen.findByRole("heading", { name: "Overview" });
    expect(screen.queryByLabelText("Gold available for flipping")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("link", { name: "Flip Budget Planner" }));

    expect(await screen.findByRole("heading", { level: 1, name: "Flip Budget Planner" })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/budget-planner");
    expect(screen.getByRole("link", { name: "Flip Budget Planner" })).toHaveAttribute("aria-current", "page");
    expect(screen.getByLabelText("Gold available for flipping")).toBeInTheDocument();
  });

  it("explains how to get a first scan when opening the budget planner directly", async () => {
    mockedApi.latestSnapshot.mockResolvedValue({ status: "empty" });
    renderApp("/budget-planner");

    expect(await screen.findByRole("heading", { name: "Your first snapshot is missing" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Build plan" })).not.toBeInTheDocument();
  });

  it("loads market filters from the URL and preserves them when clearing categories", async () => {
    // given
    mockedApi.categories.mockResolvedValue([
      { classId: 7, className: "Trade Goods", subclassId: 2, subclassName: "Elemental" },
    ]);
    const { router } = renderApp("/market?q=ore&classId=7&subclassId=2&sort=price_asc&page=3&view=individual&ignored=x");

    // when
    await screen.findByRole("heading", { name: "Browse market" });

    // then
    expect(mockedApi.items).toHaveBeenCalledTimes(1);
    expect(lastParam<URLSearchParams>(mockedApi.items.mock.calls).toString())
      .toBe("q=ore&classId=7&subclassId=2&sort=price_asc&page=3&view=individual");
    expect(screen.getByRole("searchbox", { name: "Search items" })).toHaveValue("ore");
    expect(screen.getByRole("combobox", { name: "Sort order" })).toHaveValue("price_asc");
    expect(screen.getByRole("combobox", { name: "Market display" })).toHaveValue("individual");

    // when
    fireEvent.click(screen.getByRole("link", { name: "All categories" }));

    // then
    await waitFor(() => expect(mockedApi.items).toHaveBeenCalledTimes(2));
    expect(lastParam<URLSearchParams>(mockedApi.items.mock.calls).toString()).toBe("q=ore&sort=price_asc&view=individual");
    expect(new URL(router.state.location.pathname + router.state.location.search, "http://localhost").searchParams.get("page"))
      .toBeNull();
  });

  it("loads an item detail using its full variant key", async () => {
    // given
    renderApp("/items/g%3A19019%3A45");

    // when
    await screen.findByRole("heading", { name: "Thunderfury" });

    // then
    expect(mockedApi.item).toHaveBeenCalledWith("g:19019:45");
    expect(mockedApi.history).toHaveBeenCalledWith("g:19019:45");
    expect(screen.getByText("Item #19019 · Variant g:19019:45")).toBeInTheDocument();
  });

  it("shows a route error when a page API request fails", async () => {
    // given
    mockedApi.flips.mockRejectedValue(new Error("Flip service unavailable"));
    renderApp("/flips");

    // when / then
    expect(await screen.findByText("Flip service unavailable")).toBeInTheDocument();
  });

  it("passes flip pagination and risk filters through navigation", async () => {
    // given
    mockedApi.flips.mockImplementation(async (params = new URLSearchParams()) => ({
      ...flipPage,
      page: Number(params.get("page")),
      size: Number(params.get("size")),
      total: 120,
      totalPages: 3,
      includeRisky: params.get("includeRisky") === "true",
    }));
    renderApp("/flips?page=1&size=50&includeRisky=true");

    // when
    await screen.findByRole("heading", { name: "Flip opportunities" });

    // then
    expect(lastParam<URLSearchParams>(mockedApi.flips.mock.calls).toString()).toBe("page=1&size=50&includeRisky=true");

    // when
    fireEvent.click(screen.getByRole("button", { name: "Next" }));

    // then
    await waitFor(() => expect(mockedApi.flips).toHaveBeenCalledTimes(2));
    expect(lastParam<URLSearchParams>(mockedApi.flips.mock.calls).toString()).toBe("page=2&size=50&includeRisky=true");

    // when
    fireEvent.change(screen.getByRole("combobox", { name: "Items per page" }), { target: { value: "100" } });

    // then
    await waitFor(() => expect(mockedApi.flips).toHaveBeenCalledTimes(3));
    expect(lastParam<URLSearchParams>(mockedApi.flips.mock.calls).toString()).toBe("page=0&size=100&includeRisky=true");
  });

  it("passes crafting profession and page selections through navigation", async () => {
    // given
    mockedApi.craftingFlips.mockImplementation(async (params) => ({
      ...craftingPage,
      page: Number(params.get("page")),
      size: Number(params.get("size")),
      total: 280,
    }));
    renderApp("/crafting?configured=true&profession=171&page=1&size=50");

    // when
    await screen.findByRole("heading", { name: "Crafting flips" });

    // then
    expect(lastParam<URLSearchParams>(mockedApi.craftingFlips.mock.calls).toString()).toBe("page=1&size=50&professionIds=171");

    // when
    fireEvent.change(screen.getByRole("combobox", { name: "Items per page" }), { target: { value: "100" } });

    // then
    await waitFor(() => expect(mockedApi.craftingFlips).toHaveBeenCalledTimes(2));
    expect(lastParam<URLSearchParams>(mockedApi.craftingFlips.mock.calls).toString()).toBe("page=0&size=100&professionIds=171");
    fireEvent.click(screen.getByRole("button", { name: "Next" }));
    await waitFor(() => expect(mockedApi.craftingFlips).toHaveBeenCalledTimes(3));
    expect(lastParam<URLSearchParams>(mockedApi.craftingFlips.mock.calls).toString()).toBe("page=1&size=100&professionIds=171");
  });

  it("shows polled snapshot progress and refreshes the view after sync completes", async () => {
    // given
    let resolveSync!: (result: SyncResult) => void;
    mockedApi.syncSnapshot.mockReturnValue(new Promise((resolve) => { resolveSync = resolve; }));
    const running: SnapshotSyncProgress = {
      state: "running", phase: "database", message: "Saving imported snapshot", progressPercent: 72,
      processed: 72, total: 100, priceAnomalyCount: 2, startedAt: "2026-12-17T10:00:00Z", updatedAt: "2026-12-17T10:00:05Z",
    };
    const completed: SnapshotSyncProgress = {
      ...running, state: "completed", phase: "completed", message: "Synchronization complete", progressPercent: 100,
    };
    mockedApi.snapshotSyncProgress.mockResolvedValueOnce(running).mockResolvedValueOnce(completed);
    renderApp("/");
    await screen.findByRole("heading", { name: "Overview" });

    // when
    fireEvent.click(screen.getByRole("button", { name: /Sync snapshot/ }));

    // then
    expect(await screen.findByText("Saving imported snapshot")).toBeInTheDocument();
    expect(screen.getByRole("progressbar", { name: "Synchronization progress" })).toHaveAttribute("value", "72");
    await waitFor(() => expect(mockedApi.snapshotSyncProgress).toHaveBeenCalledTimes(2), { timeout: 2_500 });
    expect(screen.getByText("Synchronization complete")).toBeInTheDocument();

    // when
    resolveSync({
      status: "imported", snapshotId: "snapshot-2", realm: "Test Realm", gameBuild: "12.0.0",
      completedAt: "2026-12-17T12:00:00Z", itemCount: 123,
    });

    // then
    expect(await screen.findByText("123 items synchronized")).toBeInTheDocument();
    await waitFor(() => expect(mockedApi.latestSnapshot).toHaveBeenCalledTimes(2));
  });

  it("shows a synchronization API error without hiding the application", async () => {
    // given
    mockedApi.syncSnapshot.mockRejectedValue(new Error("The SavedVariables export is incomplete"));
    renderApp("/");
    await screen.findByRole("heading", { name: "Overview" });

    // when
    fireEvent.click(screen.getByRole("button", { name: /Sync snapshot/ }));

    // then
    expect(await screen.findByRole("alert", {}, { timeout: 3_000 }))
      .toHaveTextContent("The SavedVariables export is incomplete");
    expect(screen.getByRole("heading", { name: "Overview" })).toBeInTheDocument();
  });

  it("shows the root error boundary when the snapshot API fails", async () => {
    // given
    mockedApi.latestSnapshot.mockRejectedValue(new Error("Snapshot backend unavailable"));

    // when
    renderApp("/");

    // then
    expect(await screen.findByText("WoWFlipper could not load backend data. Snapshot backend unavailable"))
      .toBeInTheDocument();
  });
});
