import type {
  FlipCriteria,
  CraftingPageData,
  CraftingProfession,
  FlipPage,
  ItemPage,
  MarketCategory,
  MarketItem,
  PriceHistoryPoint,
  SnapshotStatus,
  SnapshotSyncProgress,
  SyncResult,
} from "../types";

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: { Accept: "application/json", ...init?.headers },
  });
  if (!response.ok) {
    const body = await response.json().catch(() => undefined) as { detail?: string } | undefined;
    throw new Error(body?.detail ?? `API request failed (${response.status})`);
  }
  return response.json() as Promise<T>;
}

export const api = {
  latestSnapshot: () => request<SnapshotStatus>("/api/snapshots/latest"),
  syncSnapshot: () => request<SyncResult>("/api/snapshots/sync", { method: "POST" }),
  snapshotSyncProgress: () => request<SnapshotSyncProgress>("/api/snapshots/sync/status"),
  categories: () => request<MarketCategory[]>("/api/market/categories"),
  items: (params: URLSearchParams, signal?: AbortSignal) =>
    request<ItemPage>(`/api/items?${params}`, { signal }),
  item: (itemKey: string) => request<MarketItem>(`/api/items/${encodeURIComponent(itemKey)}`),
  history: (itemKey: string) =>
    request<PriceHistoryPoint[]>(`/api/items/${encodeURIComponent(itemKey)}/history`),
  flips: (params = new URLSearchParams()) => request<FlipPage>(`/api/flips?${params}`),
  flipCriteria: () => request<FlipCriteria>("/api/flips/criteria"),
  craftingProfessions: () => request<CraftingProfession[]>("/api/crafting/professions"),
  craftingFlips: (params: URLSearchParams) => request<CraftingPageData>(`/api/crafting/flips?${params}`),
};
