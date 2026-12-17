import { useState, type FormEvent } from "react";
import { Link } from "react-router";
import { api } from "../../api/client";
import type { BudgetPlan } from "../../types";
import { formatRoi } from "../../shared/ui/format";
import { ItemIcon } from "../../shared/ui/ItemIcon";
import { ItemName } from "../../shared/ui/ItemName";
import { Price } from "../../shared/ui/Price";

const BUDGET_STORAGE_KEY = "wowflipper.flipBudgetGold";
const MAX_BUDGET_COPPER = 9_000_000_000_000n;

export function parseGoldBudget(value: string): number | null {
  const normalized = value.trim().replace(",", ".");
  if (!/^\d+(?:\.\d{0,2})?$/.test(normalized)) return null;

  const [wholeGold, fractionalGold = ""] = normalized.split(".");
  const copper = BigInt(wholeGold) * 10_000n + BigInt(fractionalGold.padEnd(2, "0")) * 100n;
  if (copper <= 0n || copper > MAX_BUDGET_COPPER) return null;
  return Number(copper);
}

function savedBudget(): string {
  return typeof window === "undefined" ? "" : window.localStorage.getItem(BUDGET_STORAGE_KEY) ?? "";
}

export function BudgetPlanner() {
  const [goldBudget, setGoldBudget] = useState(savedBudget);
  const [plan, setPlan] = useState<BudgetPlan | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const budgetCopper = parseGoldBudget(goldBudget);
    if (budgetCopper == null) {
      setError("Enter a positive gold budget with up to two decimal places.");
      setPlan(null);
      return;
    }

    window.localStorage.setItem(BUDGET_STORAGE_KEY, goldBudget.trim());
    setError(null);
    setPlan(null);
    setLoading(true);
    try {
      setPlan(await api.budgetPlan(budgetCopper));
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Could not calculate the budget plan.");
    } finally {
      setLoading(false);
    }
  }

  return <section className="content-card budget-planner">
    <div className="section-heading">
      <div><div className="eyebrow">PLAN YOUR CAPITAL</div><h2>Flip budget planner</h2></div>
      <span className="budget-planner__badge">One unit per variant</span>
    </div>
    <p className="budget-planner__intro">Set the gold you can invest. The planner selects affordable buys with the highest combined estimated profit.</p>
    <form className="budget-planner__form" onSubmit={submit}>
      <label htmlFor="flip-budget-gold">Gold available for flipping</label>
      <div className="budget-planner__controls">
        <input id="flip-budget-gold" name="budget" type="text" inputMode="decimal" autoComplete="off"
          placeholder="e.g. 25000" value={goldBudget} onChange={(event) => setGoldBudget(event.target.value)}/>
        <button className="button" type="submit" disabled={loading}>{loading ? "Planning…" : "Build plan"}</button>
      </div>
    </form>
    {error && <p className="budget-planner__message budget-planner__message--error" role="alert">{error}</p>}
    {!plan && !error && <p className="budget-planner__message">Your gold budget is remembered in this browser.</p>}
    {plan && !plan.listingPricesAvailable && <p className="budget-planner__message budget-planner__message--notice">
      This export has no individual listings. Enable Auctionator Settings → Advanced → “Use alternate slower scan mode by default”, run a new scan, and wait for WoWFlipper to say “Export complete”; then use /reload and sync it here. Summary scans and “Export saved data (no listings)” only have aggregate prices.
    </p>}
    {plan?.stale && <p className="budget-planner__message budget-planner__message--notice">
      The latest market scan is more than 24 hours old. Sync a fresh scan before planning purchases.
    </p>}
    {plan && plan.listingPricesAvailable && !plan.stale && <>
      <div className="budget-planner__summary" aria-label="Budget summary">
        <BudgetMetric label="Budget" value={plan.budgetCopper}/>
        <BudgetMetric label="Invested" value={plan.investedCopper}/>
        <BudgetMetric label="Remaining" value={plan.remainingCopper}/>
        <BudgetMetric label="Estimated net profit" value={plan.expectedProfitCopper} positive/>
      </div>
      {plan.searchLimited && <p className="budget-planner__message budget-planner__message--notice">
        Many eligible variants were found; planning used a bounded search across {plan.candidatesConsidered.toLocaleString("en-US")} candidates.
      </p>}
      {plan.recommendations.length > 0 ? <div className="table-wrap">
        <table className="market-table budget-planner__table">
          <thead><tr><th>Item</th><th className="numeric">Buyout per unit</th><th className="numeric">At this price</th>
            <th className="numeric">7-day median</th><th className="numeric">Est. net profit</th><th className="numeric">ROI</th></tr></thead>
          <tbody>{plan.recommendations.map((item) => <tr key={item.itemKey}>
            <td><Link className="item-link" to={`/items/${encodeURIComponent(item.itemKey)}`}><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name}/><span><ItemName name={item.name} quality={item.quality}/></span></Link></td>
            <td className="numeric"><Price copper={item.buyoutPriceCopper}/></td>
            <td className="numeric">{item.quantityAtPrice.toLocaleString("en-US")}</td>
            <td className="numeric"><Price copper={item.referencePriceCopper}/></td>
            <td className="numeric"><Price copper={item.expectedProfitCopper} tone="positive"/></td>
            <td className="numeric"><span className="roi-pill">{formatRoi(item.roi)}</span></td>
          </tr>)}</tbody>
        </table>
      </div> : <div className="empty-state">No eligible flip fits this budget. Try a larger budget or sync a newer scan.</div>}
      <small className="budget-planner__footnote">The plan buys at most one unit per variant. Profit assumes resale at the seven-day median after auction-house fees; listings and resale prices can change.</small>
    </>}
  </section>;
}

function BudgetMetric({ label, value, positive = false }: { label: string; value: number; positive?: boolean }) {
  return <div className="budget-planner__metric"><span>{label}</span><strong className={positive ? "budget-planner__profit" : undefined}><Price copper={value}/></strong></div>;
}
