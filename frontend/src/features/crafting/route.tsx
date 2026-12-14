import { Link, useLoaderData, useRevalidator, useSearchParams } from "react-router";
import { useEffect, useState } from "react";
import { api } from "../../api/client";
import type { CraftingCatalogSyncStatus, CraftingPageData, CraftingProfession } from "../../types";
import { ItemIcon } from "../../shared/ui/ItemIcon";
import { ItemName } from "../../shared/ui/ItemName";
import { Price } from "../../shared/ui/Price";
import { formatDate, formatRoi } from "../../shared/ui/format";
import { formatSnapshotAge, getHistoryCoverage, isSnapshotStale } from "./marketData";
import { resolveProfessionSelection } from "./professionSelection";
function savedProfessions(): number[] | null {
  try {
    const stored = localStorage.getItem("wowflipper.crafting.professions");
    return stored === null ? null : JSON.parse(stored) as number[];
  } catch { return null; }
}

export async function craftingLoader({ request }: { request: Request }) {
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

export function CraftingPage() {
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
