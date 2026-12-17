export interface SnapshotStatus {
  status: "ready" | "empty";
  snapshotId?: string;
  realm?: string;
  gameBuild?: string;
  completedAt?: string;
  importedAt?: string;
  itemCount?: number;
  scanType?: string;
  stale?: boolean;
  priceAnomalyCount?: number;
  insufficientHistoryItemCount?: number;
  priceAnomalies?: PriceAnomaly[];
  message?: string;
}

export interface PriceAnomaly {
  itemKey: string;
  itemId: number;
  name: string;
  bidAnomalyType: "HIGH_PRICE" | null;
  bidPriceCopper: number | null;
  priceAnomalyType: "LOW_PRICE" | "HIGH_PRICE" | null;
  buyoutPriceCopper: number | null;
  referencePriceCopper: number | null;
  historyDays: number;
  lowThresholdCopper: number | null;
  highThresholdCopper: number | null;
  historyAnomalyType: "LOW_PRICE" | "HIGH_PRICE" | null;
  excludedHistoryPointCount: number;
  historyAnomalyPriceCopper: number | null;
  historyAnomalyDay: string | null;
}

export interface LowBuyoutOpportunity {
  itemKey: string;
  itemId: number;
  name: string;
  quality: number | null;
  iconFileId: number | null;
  availableQuantity: number;
  buyoutPriceCopper: number;
  referencePriceCopper: number;
  discountRatio: number;
  historyDays: number;
  netSellPriceCopper: number;
  expectedProfitCopper: number;
  roi: number;
}

export interface LowBuyoutOpportunityPage {
  items: LowBuyoutOpportunity[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
}

export interface SyncResult {
  status: "imported" | "unchanged";
  snapshotId: string;
  realm: string;
  gameBuild: string;
  completedAt: string;
  itemCount: number;
}

export interface SnapshotSyncProgress {
  state: "idle" | "running" | "completed" | "failed";
  phase: string;
  message: string;
  progressPercent: number;
  processed: number;
  total: number;
  priceAnomalyCount: number;
  startedAt: string | null;
  updatedAt: string;
}

export interface MarketCategory {
  classId: number;
  className: string;
  subclassId: number;
  subclassName: string;
}

export interface MarketItem {
  itemKey: string;
  itemId: number;
  name: string;
  classId: number;
  className: string;
  subclassId: number;
  subclassName: string;
  quality: number | null;
  iconFileId?: number | null;
  unitPriceCopper: number;
  buyoutPriceCopper?: number | null;
  bidPriceCopper?: number | null;
  availableQuantity: number;
  scannedAt: string;
}

export interface ItemPage {
  items: MarketItem[];
  page: number;
  size: number;
  total: number;
}

export interface MarketItemGroup {
  itemId: number;
  name: string;
  classId: number;
  className: string;
  subclassId: number;
  subclassName: string;
  quality: number | null;
  iconFileId?: number | null;
  lowestPriceCopper: number;
  availableQuantity: number;
  variants: MarketItem[];
}

export interface ItemGroupPage {
  groups: MarketItemGroup[];
  page: number;
  size: number;
  total: number;
}

export interface PriceHistoryPoint {
  day: string;
  minPriceCopper: number;
  maxPriceCopper: number;
  availableQuantity: number;
}

export interface FlipCandidate extends Omit<MarketItem, "unitPriceCopper"> {
  currentPriceCopper: number;
  currentBuyoutPriceCopper: number | null;
  currentBidPriceCopper: number | null;
  maximumPurchasePriceCopper: number;
  referencePriceCopper: number | null;
  netSellPriceCopper: number | null;
  expectedProfitCopper: number | null;
  roi: number | null;
  historyDays: number;
  recommended: boolean;
  stale: boolean;
}

export interface FlipPage {
  items: FlipCandidate[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
  totalExpectedProfitCopper: number;
  includeRisky: boolean;
  auctionHouseCut: number;
  minimumRoi: number;
}

export interface BudgetPlanItem {
  itemKey: string;
  itemId: number;
  name: string;
  quality: number | null;
  iconFileId: number | null;
  buyoutPriceCopper: number;
  quantityAtPrice: number;
  referencePriceCopper: number;
  netSellPriceCopper: number;
  expectedProfitCopper: number;
  roi: number;
  historyDays: number;
}

export interface BudgetPlan {
  budgetCopper: number;
  investedCopper: number;
  remainingCopper: number;
  expectedProfitCopper: number;
  stale: boolean;
  listingPricesAvailable: boolean;
  searchLimited: boolean;
  candidatesConsidered: number;
  auctionHouseCut: number;
  minimumRoi: number;
  recommendations: BudgetPlanItem[];
}

export interface CraftingProfession { id: number; name: string }
export interface CraftingCatalogSyncStatus {
  state: "idle" | "running" | "completed" | "failed";
  message: string;
  processed: number;
  total: number;
  recipesStored: number;
  updatedAt: string;
}
export interface CraftingMaterial {
  itemId: number; name: string; quantity: number; unitBuyoutCopper: number; totalCostCopper: number;
  availableQuantity: number;
}
export interface CraftingOpportunity {
  professionId: number; professionName: string; recipeId: string; recipeName: string;
  outputItemKey: string; outputItemId: number; outputName: string; outputQuantity: number;
  materialCostCopper: number; referencePriceCopper: number; netRevenueCopper: number;
  auctionHouseFeeCopper: number; expectedProfitCopper: number; roi: number; historyDays: number;
  outputBuyoutPriceCopper: number | null; outputAvailableQuantity: number; maximumCraftableQuantity: number;
  materials: CraftingMaterial[];
}
export interface CraftingPageData {
  items: CraftingOpportunity[]; page: number; size: number; total: number; selectedProfessions: number[];
  auctionHouseCut: number; marketDataAt: string | null; staleAfterSeconds: number;
}
