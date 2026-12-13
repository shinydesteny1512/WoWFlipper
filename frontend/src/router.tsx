import { createBrowserRouter, isRouteErrorResponse, Link, Outlet, useLoaderData, useLocation, useRevalidator, useRouteError, useSearchParams } from "react-router";
import { useEffect, useState } from "react";
import { api } from "./api/client";
import type { CraftingCatalogSyncStatus, CraftingPageData, CraftingProfession, FlipCandidate, FlipCriteria, FlipPage, ItemGroupPage, ItemPage as ItemPageData, MarketCategory, MarketItem, PriceHistoryPoint, SnapshotStatus, SnapshotSyncProgress } from "./types";
import { ErrorState } from "./shared/ui/ErrorState";
import { LoadingState } from "./shared/ui/LoadingState";
import { MarketTable } from "./shared/ui/MarketTable";
import { ItemIcon } from "./shared/ui/ItemIcon";
import { ItemName } from "./shared/ui/ItemName";
import { displayClassName, displaySubclassName } from "./features/market/categoryLabels";
import { Price } from "./shared/ui/Price";
import { PriceHistoryChart } from "./shared/ui/PriceHistoryChart";
import { SnapshotBadge } from "./shared/ui/SnapshotBadge";
import { formatDate, formatRoi, formatMoney } from "./shared/ui/format";
import { resolveProfessionSelection } from "./features/crafting/professionSelection";
import { formatSnapshotAge, getHistoryCoverage, isSnapshotStale } from "./features/crafting/marketData";
import { PriceAnomalyNotice } from "./features/market/PriceAnomalyNotice";

async function rootLoader() {
  return { snapshot: await api.latestSnapshot() };
}

async function dashboardLoader() {
  const [snapshot, flips, criteria] = await Promise.all([api.latestSnapshot(), api.flips(), api.flipCriteria()]);
  return { snapshot, flips, criteria };
}

async function marketLoader({ request }: { request: Request }) {
  const url = new URL(request.url);
  const params = new URLSearchParams();
  for (const key of ["q", "classId", "subclassId", "sort", "page", "view"]) {
    const value = url.searchParams.get(key);
    if (value) params.set(key, value);
  }
  const view = params.get("view") === "individual" ? "individual" : "grouped";
  const itemsRequest = view === "grouped" ? api.itemGroups(params, request.signal) : api.items(params, request.signal);
  const [items, categories] = await Promise.all([itemsRequest, api.categories()]);
  return { items, categories, params, view };
}

async function itemLoader({ params }: { params: Record<string, string | undefined> }) {
  const itemKey = params.itemKey;
  if (!itemKey) throw new Response("Item key is required", { status: 400 });
  const [item, history] = await Promise.all([api.item(itemKey), api.history(itemKey)]);
  return { item, history };
}

async function flipsLoader({ request }: { request: Request }) {
  const search = new URL(request.url).searchParams;
  const requestedSize = Number(search.get("size"));
  const size = [25, 50, 100].includes(requestedSize) ? requestedSize : 25;
  const requestedPage = Number(search.get("page"));
  const page = Number.isInteger(requestedPage) && requestedPage >= 0 ? requestedPage : 0;
  const includeRisky = search.get("includeRisky") === "true";
  const flipParams = new URLSearchParams({ page: String(page), size: String(size), includeRisky: String(includeRisky) });
  const [snapshot, flips, criteria] = await Promise.all([api.latestSnapshot(), api.flips(flipParams), api.flipCriteria()]);
  return { snapshot, flips, criteria };
}

function savedProfessions(): number[] | null {
  try {
    const stored = localStorage.getItem("wowflipper.crafting.professions");
    return stored === null ? null : JSON.parse(stored) as number[];
  } catch { return null; }
}

async function craftingLoader({ request }: { request: Request }) {
  const search = new URL(request.url).searchParams;
  const professions = await api.craftingProfessions();
  const selected = resolveProfessionSelection(professions, search, savedProfessions());
  const page = Math.max(0, Number(search.get("page")) || 0);
  const sizeValue = Number(search.get("size"));
  const size = [25, 50, 100].includes(sizeValue) ? sizeValue : 25;
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  selected.forEach((id) => params.append("professionIds", String(id)));
  const flips = await api.craftingFlips(params);
  return { professions, flips: flips as CraftingPageData };
}

function SnapshotSyncButton() {
  const revalidator = useRevalidator();
  const [syncing, setSyncing] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [progress, setProgress] = useState<SnapshotSyncProgress | null>(null);
  const [now, setNow] = useState(Date.now());
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    if (!syncing) return;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [syncing]);

  async function sync() {
    setSyncing(true);
    setRefreshing(false);
    setMessage("");
    setError("");
    setProgress(null);
    let keepPolling = true;
    let observedRunningSync = false;
    const syncRequest = api.syncSnapshot();
    const pollTask = (async () => {
      while (keepPolling) {
        try {
          const status = await api.snapshotSyncProgress();
          if (status.state === "running") {
            observedRunningSync = true;
            setProgress(status);
          } else if (observedRunningSync) {
            setProgress(status);
            return;
          }
        } catch {
          // Keep the main sync request alive; its response still carries any API error.
        }
        await new Promise((resolve) => window.setTimeout(resolve, 750));
      }
    })();
    try {
      const result = await syncRequest;
      keepPolling = false;
      await pollTask;
      setMessage(result.status === "imported" ? `${result.itemCount.toLocaleString("en-US")} items synchronized` : "Snapshot is already up to date");
      setRefreshing(true);
      await revalidator.revalidate();
    } catch (reason) {
      keepPolling = false;
      await pollTask;
      setError(reason instanceof Error ? reason.message : "Synchronization failed");
      const finalStatus = await api.snapshotSyncProgress().catch(() => null);
      if (finalStatus) setProgress(finalStatus);
    } finally {
      setRefreshing(false);
      setSyncing(false);
    }
  }

  const elapsedSeconds = progress?.startedAt
    ? Math.max(0, Math.floor((now - Date.parse(progress.startedAt)) / 1000))
    : 0;
  const progressMessage = refreshing
    ? "Import complete · refreshing market data"
    : progress?.message ?? "Backend is preparing synchronization …";

  return <div className="sync-control">
    <button className="button button--primary" onClick={sync} disabled={syncing}>
      <span className={syncing ? "spinner spinner--small" : "sync-icon"}>{syncing ? "" : "↻"}</span>
      {refreshing ? "Refreshing view …" : syncing ? "Synchronizing …" : "Sync snapshot"}
    </button>
    {syncing ? <div className="sync-monitor" role="status" aria-live="polite">
      <div className="sync-monitor__heading"><span>{progressMessage}</span><span>{elapsedSeconds}s</span></div>
      <progress max={100} value={refreshing ? 100 : progress?.progressPercent ?? 0} aria-label="Synchronization progress"/>
      {progress && progress.total > 0 && <small>{progress.processed.toLocaleString("en-US")} / {progress.total.toLocaleString("en-US")}</small>}
      {progress && progress.priceAnomalyCount > 0 && <small className="sync-monitor__warning">{progress.priceAnomalyCount} potential price anomalies flagged</small>}
    </div> : (message || error) && <span className={error ? "sync-message sync-message--error" : "sync-message"} role={error ? "alert" : "status"}>{error || message}</span>}
  </div>;
}

function RootLayout() {
  const { snapshot } = useLoaderData() as { snapshot: SnapshotStatus };
  const location = useLocation();
  return <div className="app-shell">
    <aside className="sidebar">
      <Link to="/" className="brand"><span className="brand-mark">W</span><span>WoW<span className="brand-accent">Flipper</span><small>MARKET INTELLIGENCE</small></span></Link>
      <div className="nav-label">AUCTION HOUSE</div>
      <nav className="main-nav" aria-label="Main navigation">
        <Link className={location.pathname === "/" ? "nav-link active" : "nav-link"} to="/"><span>◫</span>Overview</Link>
        <Link className={location.pathname.startsWith("/market") || location.pathname.startsWith("/items") ? "nav-link active" : "nav-link"} to="/market"><span>▤</span>Browse market</Link>
        <Link className={location.pathname === "/flips" ? "nav-link active" : "nav-link"} to="/flips"><span>↗</span>Flip opportunities</Link>
        <Link className={location.pathname === "/crafting" ? "nav-link active" : "nav-link"} to="/crafting"><span>⚒</span>Crafting flips</Link>
      </nav>
      <div className="sidebar-footer"><div className="connection-indicator"><span className="status-dot"/>Local database</div><small>Available on this PC only</small></div>
    </aside>
    <main className="main-area">
      <header className="topbar"><div className="breadcrumb">WoWFlipper <span>/</span> {location.pathname === "/" ? "Overview" : location.pathname.startsWith("/market") ? "Market" : location.pathname.startsWith("/items") ? "Item" : "Flip opportunities"}</div><div className="topbar-right"><SnapshotBadge snapshot={snapshot}/><SnapshotSyncButton/></div></header>
      <PriceAnomalyNotice realm={snapshot.realm ?? ""} anomalyCount={snapshot.priceAnomalyCount ?? 0}
        insufficientHistoryItemCount={snapshot.insufficientHistoryItemCount ?? 0} anomalies={snapshot.priceAnomalies ?? []}/>
      <div className="page-content"><Outlet /></div>
    </main>
  </div>;
}

function RootErrorBoundary() {
  const error = useRouteError();
  const message = isRouteErrorResponse(error) ? error.statusText || `HTTP ${error.status}` : error instanceof Error ? error.message : "Unknown error";
  return <div className="standalone-error"><ErrorState message={`WoWFlipper could not load backend data. ${message}`} /></div>;
}

function DashboardPage() {
  const { snapshot, flips, criteria } = useLoaderData() as { snapshot: SnapshotStatus; flips: FlipPage; criteria: FlipCriteria };
  const totalProfit = flips.totalExpectedProfitCopper;
  return <>
    <section className="page-heading"><div><div className="eyebrow">YOUR REALM MARKET</div><h1>Overview</h1><p>Prices and opportunities from your latest completed auction house scan.</p></div><Link to="/market" className="button button--quiet">Browse market <span>→</span></Link></section>
    {snapshot.status === "empty" ? <div className="welcome-panel"><div className="welcome-icon">⌕</div><div><h2>Your first snapshot is missing</h2><p>Run a full Auctionator scan in WoW. Then save the SavedVariables with /reload or by logging out, and sync them here.</p></div></div> : <>
      <section className="metric-grid">
        <MetricCard label="Scanned items" value={(snapshot.itemCount ?? 0).toLocaleString("en-US")} detail={`${snapshot.realm} · Build ${snapshot.gameBuild}`} icon="▤"/>
        <MetricCard label="Flip opportunities" value={flips.total.toLocaleString("en-US")} detail={`${formatRoi(criteria.minimumRoi)} minimum ROI after fees`} icon="↗" tone="green"/>
        <MetricCard label="Expected profit" value={formatMoney(totalProfit)} detail="Combined potential profit per item" icon="◈" tone="gold"/>
      </section>
      <section className="content-card"><div className="section-heading"><div><div className="eyebrow">RECENTLY SCANNED</div><h2>Top flip opportunities</h2></div><Link to="/flips" className="text-link">All opportunities <span>→</span></Link></div>
        {flips.items.length ? <FlipTable flips={flips.items.slice(0, 8)} minimumRoi={criteria.minimumRoi}/> : <div className="empty-state">No matching opportunities yet. Check that your snapshot includes at least three previous trading days.</div>}
      </section>
      <p className="snapshot-note">Latest scan: {formatDate(snapshot.completedAt)}{snapshot.stale ? <span className="stale-inline"> · Data is more than 24 hours old</span> : null}</p>
    </>}
  </>;
}

function MetricCard({ label, value, detail, icon, tone = "blue" }: { label: string; value: string; detail: string; icon: string; tone?: string }) {
  return <article className="metric-card"><span className={`metric-icon metric-icon--${tone}`}>{icon}</span><div className="metric-label">{label}</div><strong>{value}</strong><small>{detail}</small></article>;
}

function MarketPage() {
  const { items, categories, params, view } = useLoaderData() as {
    items: ItemPageData | ItemGroupPage; categories: MarketCategory[]; params: URLSearchParams;
    view: "grouped" | "individual";
  };
  const url = new URLSearchParams(params);
  const selectedClass = Number(url.get("classId"));
  const selectedSubclass = Number(url.get("subclassId"));
  const individualItems = "items" in items ? items.items : [];
  const groups = "groups" in items ? items.groups : undefined;

  return <>
    <section className="page-heading">
      <div>
        <div className="eyebrow">MARKET OVERVIEW</div>
        <h1>Browse market</h1>
        <p>Realm prices organized by WoW auction house categories.</p>
      </div>
      <span className="result-count">
        {items.total.toLocaleString("en-US")} {view === "grouped" ? "item groups" : "items"}
      </span>
    </section>
    <div className="market-layout">
      <aside className="category-panel">
        <h2>Categories</h2>
        <Link className={!selectedClass ? "category-link selected" : "category-link"}
          to={marketCategoryUrl(url)}>All categories</Link>
        {Array.from(new Map(categories.map((category) => [category.classId, category.className])).entries())
          .map(([id, name]) => <div key={id} className="category-group">
            <Link className={selectedClass === id ? "category-link selected" : "category-link"}
              to={marketCategoryUrl(url, id)}>{displayClassName(id, name)}</Link>
            {selectedClass === id && categories.filter((category) => category.classId === id)
              .map((category) => <Link key={category.subclassId}
                className={selectedSubclass === category.subclassId ? "subcategory-link selected" : "subcategory-link"}
                to={marketCategoryUrl(url, id, category.subclassId)}>
                {displaySubclassName(id, category.subclassId, category.subclassName)}
              </Link>)}
          </div>)}
      </aside>
      <section className="content-card market-card">
        <form className="market-toolbar" method="get">
          <label className="search-box">
            <span>⌕</span>
            <input type="search" name="q" defaultValue={url.get("q") ?? ""}
              placeholder="Search items …" aria-label="Search items"/>
            {selectedClass > 0 && <input type="hidden" name="classId" value={selectedClass}/>}
            {selectedSubclass > 0 && <input type="hidden" name="subclassId" value={selectedSubclass}/>}
          </label>
          <select name="sort" defaultValue={url.get("sort") ?? "name"} aria-label="Sort order">
            <option value="name">Name</option>
            <option value="price_asc">Price: low to high</option>
            <option value="price_desc">Price: high to low</option>
            <option value="quantity_desc">Availability</option>
          </select>
          <select name="view" defaultValue={view} aria-label="Market display">
            <option value="grouped">Grouped by item</option>
            <option value="individual">Individual variants</option>
          </select>
          <button className="button button--quiet" type="submit">Apply</button>
        </form>
        <MarketTable items={individualItems} groups={groups}/>
        {items.total > items.size && <div className="pagination">
          <span>Page {items.page + 1} of {Math.ceil(items.total / items.size)}</span>
          <div>
            <Link className={items.page === 0 ? "button button--quiet disabled" : "button button--quiet"}
              aria-disabled={items.page === 0} to={marketPageUrl(url, Math.max(items.page - 1, 0))}>Previous</Link>
            <Link className="button button--quiet" to={marketPageUrl(url, items.page + 1)}>Next</Link>
          </div>
        </div>}
      </section>
    </div>
  </>;
}

function marketPageUrl(params: URLSearchParams, page: number) {
  const next = new URLSearchParams(params);
  if (page === 0) next.delete("page"); else next.set("page", String(page));
  return `/market?${next.toString()}`;
}

function marketCategoryUrl(params: URLSearchParams, classId?: number, subclassId?: number) {
  const next = new URLSearchParams(params);
  next.delete("page");
  next.delete("classId");
  next.delete("subclassId");
  if (classId !== undefined) next.set("classId", String(classId));
  if (subclassId !== undefined) next.set("subclassId", String(subclassId));
  return next.size ? `/market?${next.toString()}` : "/market";
}

function ItemPage() {
  const { item, history } = useLoaderData() as { item: MarketItem; history: PriceHistoryPoint[] };
  return <>
    <div className="eyebrow">{displayClassName(item.classId, item.className)} <span>›</span> {displaySubclassName(item.classId, item.subclassId, item.subclassName)}</div>
    <section className="item-heading"><div className="item-title"><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name} size="large"/><div><h1><ItemName name={item.name} quality={item.quality}/></h1><p>Item #{item.itemId} · Variant {item.itemKey}</p></div></div><Link to="/market" className="button button--quiet">← Back to market</Link></section>
    <section className="item-metrics"><div className="content-card"><span className="metric-label">Current lowest price</span><strong className="large-price"><Price copper={item.unitPriceCopper}/></strong><small>Last scanned {formatDate(item.scannedAt)}</small></div><div className="content-card"><span className="metric-label">Available quantity</span><strong>{item.availableQuantity.toLocaleString("en-US")}</strong><small>Units in the latest scan</small></div></section>
    <section className="content-card"><div className="section-heading"><div><div className="eyebrow">PRICE HISTORY</div><h2>Daily low prices</h2></div><span className="muted">Prices in gold, silver, and copper</span></div><PriceHistoryChart points={history}/></section>
  </>;
}

function FlipsPage() {
  const { snapshot, flips, criteria } = useLoaderData() as { snapshot: SnapshotStatus; flips: FlipPage; criteria: FlipCriteria };
  const [, setSearchParams] = useSearchParams();
  const firstItem = flips.total === 0 ? 0 : flips.page * flips.size + 1;
  const lastItem = Math.min((flips.page + 1) * flips.size, flips.total);

  function updateFlipSearch(updates: { page?: number; size?: number; includeRisky?: boolean }) {
    setSearchParams((current) => {
      const next = new URLSearchParams(current);
      if (updates.page !== undefined) next.set("page", String(updates.page));
      if (updates.size !== undefined) next.set("size", String(updates.size));
      if (updates.includeRisky !== undefined) next.set("includeRisky", String(updates.includeRisky));
      return next;
    });
  }

  return <>
    <section className="page-heading"><div><div className="eyebrow">BUY · RESELL</div><h1>Flip opportunities</h1><p>Current low prices below the 7-day median, after a {`${(criteria.auctionHouseCut * 100).toLocaleString("en-US")} %`} auction house cut.</p></div><span className="result-count">{flips.total.toLocaleString("en-US")} opportunities</span></section>
    {snapshot.status === "ready" && snapshot.stale && <div className="notice notice--warning">The latest snapshot is more than 24 hours old. Run a new scan in WoW and sync it here.</div>}
    <section className="content-card"><div className="flip-rule"><span className="rule-icon">i</span><span>Flip criteria: positive expected profit and at least {formatRoi(criteria.minimumRoi)} ROI after auction house fees. At least three historical daily values are required. The maximum purchase price is the same for Buyout and Bid.</span></div>
      <div className="flip-controls">
        <label className="flip-risk-toggle"><input type="checkbox" checked={flips.includeRisky} onChange={(event) => updateFlipSearch({ page: 0, includeRisky: event.target.checked })}/><span>Show risky options (fewer than 10 available)</span></label>
        <label className="flip-page-size">Items per page<select value={flips.size} onChange={(event) => updateFlipSearch({ page: 0, size: Number(event.target.value) })}><option value={25}>25</option><option value={50}>50</option><option value={100}>100</option></select></label>
      </div>
      {flips.items.length ? <FlipTable flips={flips.items} minimumRoi={criteria.minimumRoi}/> : <div className="empty-state">There are currently no candidates that meet all criteria.</div>}
      <div className="flip-pagination"><span>{firstItem}–{lastItem} of {flips.total.toLocaleString("en-US")}</span><div><button type="button" className="button button--quiet" disabled={flips.page === 0} onClick={() => updateFlipSearch({ page: flips.page - 1 })}>Previous</button><span>Page {flips.totalPages === 0 ? 0 : flips.page + 1} of {flips.totalPages}</span><button type="button" className="button button--quiet" disabled={flips.page + 1 >= flips.totalPages} onClick={() => updateFlipSearch({ page: flips.page + 1 })}>Next</button></div></div>
    </section>
  </>;
}

function FlipTable({ flips, minimumRoi }: { flips: FlipCandidate[]; minimumRoi: number }) {
  return <div className="table-scroll"><table className="market-table flip-table"><thead><tr><th>Item</th><th className="numeric">Buyout</th><th className="numeric">Next bid</th><th className="numeric">Resell reference</th><th className="numeric">Profit / unit</th><th className="numeric">ROI</th><th className="numeric">Quantity</th></tr></thead><tbody>
    {flips.map((flip) => <tr key={flip.itemKey}><td><Link className="item-link" to={`/items/${encodeURIComponent(flip.itemKey)}`}><ItemIcon itemId={flip.itemId} iconFileId={flip.iconFileId} name={flip.name}/><span><ItemName name={flip.name} quality={flip.quality}/><small>{displayClassName(flip.classId, flip.className)} · {displaySubclassName(flip.classId, flip.subclassId, flip.subclassName)}</small></span></Link></td><td className="numeric"><PurchasePrice current={flip.currentBuyoutPriceCopper} maximum={flip.maximumPurchasePriceCopper} minimumRoi={minimumRoi}/></td><td className="numeric"><PurchasePrice current={flip.currentBidPriceCopper} maximum={flip.maximumPurchasePriceCopper} minimumRoi={minimumRoi}/></td><td className="numeric"><Price copper={flip.referencePriceCopper}/></td><td className="numeric"><Price copper={flip.expectedProfitCopper} tone="positive"/></td><td className="numeric"><span className="roi-pill">{formatRoi(flip.roi)}</span></td><td className="numeric">{flip.availableQuantity.toLocaleString("en-US")}</td></tr>)}
  </tbody></table></div>;
}

function CraftingPage() {
  const { professions, flips } = useLoaderData() as { professions: CraftingProfession[]; flips: CraftingPageData };
  const [, setSearchParams] = useSearchParams();
  const revalidator = useRevalidator();
  const [catalogSyncing, setCatalogSyncing] = useState(false);
  const [catalogSync, setCatalogSync] = useState<CraftingCatalogSyncStatus | null>(null);
  const [catalogSyncError, setCatalogSyncError] = useState("");
  const [now, setNow] = useState(Date.now());
  const selected = new Set(flips.selectedProfessions);

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 60_000);
    return () => window.clearInterval(timer);
  }, []);
  useEffect(() => {
    if (!catalogSyncing) return;
    let active = true;
    async function pollCatalogSync() {
      try {
        const status = await api.craftingCatalogSyncStatus();
        if (!active) return;
        setCatalogSync(status);
        if (status.state === "completed") {
          setCatalogSyncing(false);
          revalidator.revalidate();
        } else if (status.state === "failed") {
          setCatalogSyncing(false);
          setCatalogSyncError(status.message);
        }
      } catch (reason) {
        if (active) {
          setCatalogSyncing(false);
          setCatalogSyncError(reason instanceof Error ? reason.message : "Recipe synchronization failed");
        }
      }
    }
    const timer = window.setInterval(() => { void pollCatalogSync(); }, 750);
    void pollCatalogSync();
    return () => { active = false; window.clearInterval(timer); };
  }, [catalogSyncing, revalidator]);

  async function syncSelectedRecipes() {
    setCatalogSyncError("");
    try {
      const status = await api.syncCraftingCatalog([...selected]);
      setCatalogSync(status);
      setCatalogSyncing(status.state === "running");
    } catch (reason) {
      setCatalogSyncError(reason instanceof Error ? reason.message : "Could not start recipe synchronization");
    }
  }

  function updateSelection(next: number[]) {
    localStorage.setItem("wowflipper.crafting.professions", JSON.stringify(next));
    setSearchParams((current) => {
      const params = new URLSearchParams(current);
      params.delete("profession");
      params.set("configured", "true");
      next.forEach((id) => params.append("profession", String(id)));
      params.delete("page");
      return params;
    });
  }
  function toggleProfession(id: number) {
    const next = new Set(selected);
    if (next.has(id)) next.delete(id); else next.add(id);
    updateSelection([...next]);
  }
  function updatePage(page: number) {
    setSearchParams((current) => { const params = new URLSearchParams(current); params.set("page", String(page)); return params; });
  }
  const first = flips.total === 0 ? 0 : flips.page * flips.size + 1;
  const last = Math.min((flips.page + 1) * flips.size, flips.total);
  const snapshotAge = formatSnapshotAge(flips.marketDataAt, now);
  const snapshotStale = isSnapshotStale(flips.marketDataAt, flips.staleAfterSeconds, now);

  return <>
    <section className="page-heading"><div><div className="eyebrow">PROFESSIONS · MATERIALS · RESELL</div><h1>Crafting flips</h1><p>Estimate craft costs from current Buyouts against the median daily low from the seven complete days before the latest scan.</p></div><span className="result-count">{flips.total.toLocaleString("en-US")} opportunities</span></section>
    <section className="content-card"><div className="section-heading"><div><h2>Show professions</h2><p>Select which professions to include in these opportunities.</p></div><div><button className="text-button" onClick={() => updateSelection(professions.map((profession) => profession.id))}>Select all</button> <button className="text-button" onClick={() => updateSelection([])}>Clear</button></div></div>
      {professions.length ? <div className="profession-filter">{professions.map((profession) => <label key={profession.id}><input type="checkbox" checked={selected.has(profession.id)} onChange={() => toggleProfession(profession.id)}/>{profession.name}</label>)}</div> : <div className="empty-state">No profession catalog is available. Configure Blizzard API credentials or open a profession in WoW and sync the snapshot.</div>}
      <div className="catalog-sync-control">
        <button className="button button--quiet" type="button" disabled={catalogSyncing || selected.size === 0} onClick={() => void syncSelectedRecipes()}>
          {catalogSyncing ? "Loading Blizzard recipes …" : "Sync Blizzard recipes for selected professions"}
        </button>
        <small>Blizzard recipes are preferred when complete; captured add-on recipes remain the fallback.</small>
        {catalogSyncing && catalogSync && <div className="sync-monitor" role="status" aria-live="polite">
          <span>{catalogSync.message}</span>
          <progress max={Math.max(catalogSync.total, 1)} value={catalogSync.processed} aria-label="Blizzard recipe synchronization progress"/>
          {catalogSync.total > 0 && <small>{catalogSync.processed.toLocaleString("en-US")} / {catalogSync.total.toLocaleString("en-US")}</small>}
        </div>}
        {catalogSync && !catalogSyncing && catalogSync.state === "completed" && <small role="status">{catalogSync.message}</small>}
        {catalogSyncError && <small className="sync-message--error" role="alert">{catalogSyncError}</small>}
      </div>
    </section>
    <section className="content-card"><div className="section-heading"><div><h2>Crafting opportunities</h2><p>Material stock, output listings and history coverage show how much market evidence supports each estimate.</p></div><label className="flip-page-size">Items per page<select value={flips.size} onChange={(event) => setSearchParams((current) => { const params = new URLSearchParams(current); params.set("size", event.target.value); params.delete("page"); return params; })}><option value={25}>25</option><option value={50}>50</option><option value={100}>100</option></select></label></div>
      <div className={`crafting-assumptions${snapshotStale ? " crafting-assumptions--stale" : ""}`}>
        <strong>{flips.marketDataAt ? <>Market prices are from a snapshot <time dateTime={flips.marketDataAt} title={formatDate(flips.marketDataAt)}>{snapshotAge}</time>{snapshotStale ? " · stale" : ""}.</> : "No market snapshot is available."}</strong>
        <span>Buyout costs use the selected reagent listings. Resale uses the historical median per unit; a {(flips.auctionHouseCut * 100).toLocaleString("en-US")} % AH cut is applied, and derived copper amounts are rounded down. Results are estimates, not guaranteed sales; deposit costs are not included.</span>
      </div>
      {flips.items.length ? <div className="table-scroll"><table className="market-table crafting-table"><thead><tr><th>Crafted item</th><th>Profession / recipe</th><th>Materials and stock</th><th className="numeric">Cost / craft</th><th>Current output market</th><th className="numeric">Resell median / unit</th><th className="numeric">AH fee / net resale</th><th className="numeric">Profit / craft</th><th className="numeric">ROI</th><th>History coverage</th></tr></thead><tbody>{flips.items.map((row) => {
        const history = getHistoryCoverage(row.historyDays);
        return <tr key={`${row.professionId}-${row.recipeId}-${row.outputItemKey}`}>
          <td><Link className="item-link" to={`/items/${encodeURIComponent(row.outputItemKey)}`}><ItemIcon itemId={row.outputItemId} name={row.outputName}/><span><ItemName name={row.outputName} quality={null}/><small>makes {row.outputQuantity}</small></span></Link></td>
          <td>{row.professionName}<small>{row.recipeName}</small></td>
          <td><ul className="crafting-materials">{row.materials.map((material) => <li key={material.itemId}><span>{material.quantity} × {material.name}</span><small><Price copper={material.unitBuyoutCopper}/> each · {material.availableQuantity.toLocaleString("en-US")} listed</small></li>)}</ul><small className="crafting-liquidity">Input stock at these listings: up to {row.maximumCraftableQuantity.toLocaleString("en-US")} crafts</small></td>
          <td className="numeric"><Price copper={row.materialCostCopper}/></td>
          <td><div className="crafting-output-market"><Price copper={row.outputBuyoutPriceCopper}/><small>{row.outputAvailableQuantity.toLocaleString("en-US")} output units listed</small></div></td>
          <td className="numeric"><Price copper={row.referencePriceCopper}/></td>
          <td className="numeric"><span className="crafting-fee"><small>Fee ({(flips.auctionHouseCut * 100).toLocaleString("en-US")}%) <Price copper={row.auctionHouseFeeCopper}/></small><strong>Net / craft <Price copper={row.netRevenueCopper}/></strong></span></td>
          <td className="numeric"><Price copper={row.expectedProfitCopper} tone="positive"/></td>
          <td className="numeric"><span className="roi-pill">{formatRoi(row.roi)}</span></td>
          <td><span className={`history-coverage history-coverage--${history.label.toLowerCase()}`}>{history.label}</span><small>{history.days}/7 days</small></td>
        </tr>;
      })}</tbody></table></div> : <div className="empty-state">No crafting flips meet the current price and history criteria.</div>}
      <div className="flip-pagination"><span>{first}–{last} of {flips.total.toLocaleString("en-US")}</span><div><button className="button button--quiet" disabled={flips.page === 0} onClick={() => updatePage(flips.page - 1)}>Previous</button><span>Page {flips.total ? flips.page + 1 : 0} of {Math.ceil(flips.total / flips.size)}</span><button className="button button--quiet" disabled={last >= flips.total} onClick={() => updatePage(flips.page + 1)}>Next</button></div></div>
    </section>
  </>;
}

function PurchasePrice({ current, maximum, minimumRoi }: { current: number | null; maximum: number; minimumRoi: number }) {
  return <span className="purchase-price"><Price copper={current}/><small>Max at {formatRoi(minimumRoi)} ROI: <Price copper={maximum}/></small></span>;
}

function RouteErrorBoundary() {
  const error = useRouteError();
  const message = isRouteErrorResponse(error) ? error.statusText || `HTTP ${error.status}` : error instanceof Error ? error.message : "Unknown error";
  return <ErrorState message={message} onRetry={() => window.location.reload()}/>;
}

function RouteLoading() { return <LoadingState/>; }

export const router = createBrowserRouter([
  {
    path: "/",
    Component: RootLayout,
    loader: rootLoader,
    ErrorBoundary: RootErrorBoundary,
    children: [
      { index: true, loader: dashboardLoader, Component: DashboardPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "market", loader: marketLoader, Component: MarketPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "items/:itemKey", loader: itemLoader, Component: ItemPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "flips", loader: flipsLoader, Component: FlipsPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "crafting", loader: craftingLoader, Component: CraftingPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
    ],
  },
]);
