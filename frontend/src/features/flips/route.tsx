import { useLoaderData, useRouteLoaderData, useSearchParams } from "react-router";
import { api } from "../../api/client";
import type { FlipPage, SnapshotStatus } from "../../types";
import { formatRoi } from "../../shared/ui/format";
import { FlipTable } from "./FlipTable";
export async function flipsLoader({ request }: { request: Request }) {
  const search = new URL(request.url).searchParams;
  const requestedSize = Number(search.get("size"));
  const size = [25, 50, 100].includes(requestedSize) ? requestedSize : 25;
  const requestedPage = Number(search.get("page"));
  const page = Number.isInteger(requestedPage) && requestedPage >= 0 ? requestedPage : 0;
  const includeRisky = search.get("includeRisky") === "true";
  const flipParams = new URLSearchParams({ page: String(page), size: String(size), includeRisky: String(includeRisky) });
  return { flips: await api.flips(flipParams) };
}

export function FlipsPage() {
  const { snapshot } = useRouteLoaderData("root") as { snapshot: SnapshotStatus };
  const { flips } = useLoaderData() as { flips: FlipPage };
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
    <section className="page-heading"><div><div className="eyebrow">BUY · RESELL</div><h1>Flip opportunities</h1><p>Current low prices below the 7-day median, after a {`${(flips.auctionHouseCut * 100).toLocaleString("en-US")} %`} auction house cut.</p></div><span className="result-count">{flips.total.toLocaleString("en-US")} opportunities</span></section>
    {snapshot.status === "ready" && snapshot.stale && <div className="notice notice--warning">The latest snapshot is more than 24 hours old. Run a new scan in WoW and sync it here.</div>}
    <section className="content-card"><div className="flip-rule"><span className="rule-icon">i</span><span>Flip criteria: positive expected profit and at least {formatRoi(flips.minimumRoi)} ROI after auction house fees. At least three historical daily values are required. The maximum purchase price is the same for Buyout and Bid.</span></div>
      <div className="flip-controls">
        <label className="flip-risk-toggle"><input type="checkbox" checked={flips.includeRisky} onChange={(event) => updateFlipSearch({ page: 0, includeRisky: event.target.checked })}/><span>Show risky options (fewer than 10 available)</span></label>
        <label className="flip-page-size">Items per page<select value={flips.size} onChange={(event) => updateFlipSearch({ page: 0, size: Number(event.target.value) })}><option value={25}>25</option><option value={50}>50</option><option value={100}>100</option></select></label>
      </div>
      {flips.items.length ? <FlipTable flips={flips.items} minimumRoi={flips.minimumRoi}/> : <div className="empty-state">There are currently no candidates that meet all criteria.</div>}
      <div className="flip-pagination"><span>{firstItem}–{lastItem} of {flips.total.toLocaleString("en-US")}</span><div><button type="button" className="button button--quiet" disabled={flips.page === 0} onClick={() => updateFlipSearch({ page: flips.page - 1 })}>Previous</button><span>Page {flips.totalPages === 0 ? 0 : flips.page + 1} of {flips.totalPages}</span><button type="button" className="button button--quiet" disabled={flips.page + 1 >= flips.totalPages} onClick={() => updateFlipSearch({ page: flips.page + 1 })}>Next</button></div></div>
    </section>
  </>;
}
