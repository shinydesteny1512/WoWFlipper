import { Link } from "react-router";
import type { LowBuyoutOpportunityPage } from "../../types";
import { ItemIcon } from "../../shared/ui/ItemIcon";
import { ItemName } from "../../shared/ui/ItemName";
import { Price } from "../../shared/ui/Price";
import { formatRoi } from "../../shared/ui/format";

export function LowBuyoutOpportunities({ opportunities, onPageChange, stale }: {
  opportunities: LowBuyoutOpportunityPage;
  onPageChange: (page: number) => void;
  stale: boolean;
}) {
  const firstItem = opportunities.total === 0 ? 0 : opportunities.page * opportunities.size + 1;
  const lastItem = Math.min((opportunities.page + 1) * opportunities.size, opportunities.total);

  return <section id="unusual-low-prices" className="content-card low-buyout-card">
    <div className="section-heading">
      <div><div className="eyebrow">LOW BUYOUT FLAGS · REVIEW BEFORE BUYING</div><h2>Unusually low prices</h2></div>
      <span className="result-count">{opportunities.total.toLocaleString("en-US")} items</span>
    </div>
    <p className="low-buyout-intro">These current Buyouts are far below their seven-day median. Profit and ROI are estimates assuming resale at that median after the auction house fee; a flagged price is not proof of a bargain or a sale.</p>
    {stale && <div className="notice notice--warning">This snapshot is more than 24 hours old. Confirm prices in WoW before acting.</div>}
    {opportunities.items.length > 0 ? <div className="table-scroll">
      <table className="market-table low-buyout-table">
        <thead><tr><th>Item</th><th className="numeric">Current Buyout</th><th className="numeric">7-day median</th><th className="numeric">Potential net / unit</th><th className="numeric">ROI</th><th className="numeric">Quantity listed</th><th>History</th></tr></thead>
        <tbody>{opportunities.items.map((item) => <tr key={item.itemKey}>
          <td><Link className="item-link" to={`/items/${encodeURIComponent(item.itemKey)}`}><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name}/><span><ItemName name={item.name} quality={item.quality}/><small>{formatRoi(item.discountRatio)} below median</small></span></Link></td>
          <td className="numeric"><Price copper={item.buyoutPriceCopper}/></td>
          <td className="numeric"><Price copper={item.referencePriceCopper}/></td>
          <td className="numeric"><Price copper={item.expectedProfitCopper} tone="positive"/></td>
          <td className="numeric"><span className="roi-pill">{formatRoi(item.roi)}</span></td>
          <td className="numeric">{item.availableQuantity.toLocaleString("en-US")}</td>
          <td>{item.historyDays}/7 days</td>
        </tr>)}</tbody>
      </table>
    </div> : <div className="empty-state">No current low Buyouts with a positive estimated resale margin.</div>}
    <small className="low-buyout-footnote">Quantity is the total across listings for this variant; it does not mean every unit is available at the displayed lowest Buyout.</small>
    <div className="flip-pagination"><span>{firstItem}–{lastItem} of {opportunities.total.toLocaleString("en-US")}</span><div>
      <button type="button" className="button button--quiet" disabled={opportunities.page === 0} onClick={() => onPageChange(opportunities.page - 1)}>Previous</button>
      <span>Page {opportunities.totalPages === 0 ? 0 : opportunities.page + 1} of {opportunities.totalPages}</span>
      <button type="button" className="button button--quiet" disabled={opportunities.page + 1 >= opportunities.totalPages} onClick={() => onPageChange(opportunities.page + 1)}>Next</button>
    </div></div>
  </section>;
}
