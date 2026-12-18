import { isRouteErrorResponse, Link, NavLink, Outlet, useLoaderData, useLocation, useRevalidator, useRouteError } from "react-router";
import { useEffect, useState } from "react";
import { api } from "../api/client";
import type { SnapshotStatus, SnapshotSyncProgress } from "../types";
import { ErrorState } from "../shared/ui/ErrorState";
import { SnapshotBadge } from "../shared/ui/SnapshotBadge";
import { PriceAnomalyNotice } from "../features/market/PriceAnomalyNotice";

const pageNames: Record<string, string> = {
  "": "Overview",
  market: "Market",
  items: "Item",
  flips: "Flip opportunities",
  "budget-planner": "Flip Budget Planner",
  crafting: "Crafting flips",
};

export async function rootLoader() {
  return { snapshot: await api.latestSnapshot() };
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

export function RootLayout() {
  const { snapshot } = useLoaderData() as { snapshot: SnapshotStatus };
  const { pathname } = useLocation();
  const section = pathname.split("/")[1];
  return <div className="app-shell">
    <aside className="sidebar">
      <Link to="/" className="brand"><span className="brand-mark">W</span><span>WoW<span className="brand-accent">Flipper</span><small>MARKET INTELLIGENCE</small></span></Link>
      <div className="nav-label">AUCTION HOUSE</div>
      <nav className="main-nav" aria-label="Main navigation">
        <Link className={pathname === "/" ? "nav-link active" : "nav-link"} to="/"><span>◫</span>Overview</Link>
        <Link className={section === "market" || section === "items" ? "nav-link active" : "nav-link"} to="/market"><span>▤</span>Browse market</Link>
        <Link className={pathname === "/flips" ? "nav-link active" : "nav-link"} to="/flips"><span>↗</span>Flip opportunities</Link>
        <NavLink className="nav-link" to="/budget-planner" end><span aria-hidden="true">◈</span>Flip Budget Planner</NavLink>
        <Link className={pathname === "/crafting" ? "nav-link active" : "nav-link"} to="/crafting"><span>⚒</span>Crafting flips</Link>
      </nav>
      <div className="sidebar-footer"><div className="connection-indicator"><span className="status-dot"/>Local database</div><small>Available on this PC only</small></div>
    </aside>
    <main className="main-area">
      <header className="topbar"><div className="breadcrumb">WoWFlipper <span>/</span> {pageNames[section]}</div><div className="topbar-right"><SnapshotBadge snapshot={snapshot}/><SnapshotSyncButton/></div></header>
      <PriceAnomalyNotice realm={snapshot.realm ?? ""} anomalyCount={snapshot.priceAnomalyCount ?? 0}
        insufficientHistoryItemCount={snapshot.insufficientHistoryItemCount ?? 0} anomalies={snapshot.priceAnomalies ?? []}/>
      <div className="page-content"><Outlet /></div>
    </main>
  </div>;
}

export function RootErrorBoundary() {
  const error = useRouteError();
  const message = isRouteErrorResponse(error) ? error.statusText || `HTTP ${error.status}` : error instanceof Error ? error.message : "Unknown error";
  return <div className="standalone-error"><ErrorState message={`WoWFlipper could not load backend data. ${message}`} /></div>;
}
