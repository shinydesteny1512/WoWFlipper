import { Link, useLoaderData, useRouteLoaderData, useSearchParams } from "react-router";
import { api } from "../../api/client";
import type { FlipPage, LowBuyoutOpportunityPage, SnapshotStatus } from "../../types";
import { FlipTable } from "../flips/FlipTable";
import { formatDate, formatMoney, formatRoi } from "../../shared/ui/format";
import { LowBuyoutOpportunities } from "./LowBuyoutOpportunities";
import { BudgetPlanner } from "./BudgetPlanner";

export async function dashboardLoader({ request }: { request: Request }) {
  const requestedPage = Number(new URL(request.url).searchParams.get("lowPage"));
  const lowPage = Number.isSafeInteger(requestedPage) && requestedPage >= 0 ? requestedPage : 0;
  const [flips, lowBuyoutOpportunities] = await Promise.all([
    api.flips(),
    api.lowBuyoutOpportunities(lowPage),
  ]);
  return { flips, lowBuyoutOpportunities };
}

export function DashboardPage() {
  const { snapshot } = useRouteLoaderData("root") as { snapshot: SnapshotStatus };
  const { flips, lowBuyoutOpportunities } = useLoaderData() as {
    flips: FlipPage;
    lowBuyoutOpportunities: LowBuyoutOpportunityPage;
  };
  const [, setSearchParams] = useSearchParams();
  const totalProfit = flips.totalExpectedProfitCopper;
  return <>
    <section className="page-heading"><div><div className="eyebrow">YOUR REALM MARKET</div><h1>Overview</h1><p>Prices and opportunities from your latest completed auction house scan.</p></div><Link to="/market" className="button button--quiet">Browse market <span>→</span></Link></section>
    {snapshot.status === "empty" ? <div className="welcome-panel"><div className="welcome-icon">⌕</div><div><h2>Your first snapshot is missing</h2><p>Run a full Auctionator scan in WoW. Then save the SavedVariables with /reload or by logging out, and sync them here.</p></div></div> : <>
      <section className="metric-grid">
        <MetricCard label="Scanned items" value={(snapshot.itemCount ?? 0).toLocaleString("en-US")} detail={`${snapshot.realm} · Build ${snapshot.gameBuild}`} icon="▤"/>
        <MetricCard label="Flip opportunities" value={flips.total.toLocaleString("en-US")} detail={`${formatRoi(flips.minimumRoi)} minimum ROI after fees`} icon="↗" tone="green"/>
        <MetricCard label="Expected profit" value={formatMoney(totalProfit)} detail="Combined potential profit per item" icon="◈" tone="gold"/>
      </section>
      <BudgetPlanner/>
      <LowBuyoutOpportunities opportunities={lowBuyoutOpportunities} stale={snapshot.stale ?? false}
        onPageChange={(page) => setSearchParams((current) => {
          const next = new URLSearchParams(current);
          next.set("lowPage", String(page));
          return next;
        })}/>
      <section className="content-card"><div className="section-heading"><div><div className="eyebrow">RECENTLY SCANNED</div><h2>Top flip opportunities</h2></div><Link to="/flips" className="text-link">All opportunities <span>→</span></Link></div>
        {flips.items.length ? <FlipTable flips={flips.items.slice(0, 8)} minimumRoi={flips.minimumRoi}/> : <div className="empty-state">No matching opportunities yet. Check that your snapshot includes at least three previous trading days.</div>}
      </section>
      <p className="snapshot-note">Latest scan: {formatDate(snapshot.completedAt)}{snapshot.stale ? <span className="stale-inline"> · Data is more than 24 hours old</span> : null}</p>
    </>}
  </>;
}

function MetricCard({ label, value, detail, icon, tone = "blue" }: { label: string; value: string; detail: string; icon: string; tone?: string }) {
  return <article className="metric-card"><span className={`metric-icon metric-icon--${tone}`}>{icon}</span><div className="metric-label">{label}</div><strong>{value}</strong><small>{detail}</small></article>;
}
