import { useMemo, useState } from "react";
import { Link } from "react-router";
import type { PriceAnomaly } from "../../types";
import { Price } from "../../shared/ui/Price";

const REVIEWED_KEY = "wowflipper.price-anomalies.reviewed";

function readReviewedItems(): Set<string> {
  try {
    const stored = localStorage.getItem(REVIEWED_KEY);
    const values: unknown = stored ? JSON.parse(stored) : [];
    return new Set(Array.isArray(values) ? values.filter((value): value is string => typeof value === "string") : []);
  } catch {
    return new Set();
  }
}

export function PriceAnomalyNotice({ realm, anomalyCount, insufficientHistoryItemCount, anomalies }: {
  realm: string;
  anomalyCount: number;
  insufficientHistoryItemCount: number;
  anomalies: PriceAnomaly[];
}) {
  const [reviewedItems, setReviewedItems] = useState(readReviewedItems);
  const [showReviewed, setShowReviewed] = useState(false);
  const itemKeys = useMemo(() => anomalies.map((anomaly) => `${realm}:${anomaly.itemKey}`), [anomalies, realm]);
  const reviewedCount = itemKeys.filter((key) => reviewedItems.has(key)).length;
  const visibleAnomalies = anomalies.filter((_, index) => showReviewed || !reviewedItems.has(itemKeys[index]));

  function toggleReviewed(itemKey: string) {
    const key = `${realm}:${itemKey}`;
    const next = new Set(reviewedItems);
    if (next.has(key)) next.delete(key);
    else next.add(key);
    setReviewedItems(next);
    try {
      localStorage.setItem(REVIEWED_KEY, JSON.stringify([...next]));
    } catch {
      // The review action still applies for this page session when browser storage is unavailable.
    }
  }

  if (anomalyCount === 0 && insufficientHistoryItemCount === 0) return null;

  return <section className="price-anomaly-notice" aria-label="Price anomaly review">
    <div className="price-anomaly-notice__summary">
      {anomalyCount > 0 && <><strong>Unusual prices detected</strong><p>{anomalyCount} item{anomalyCount === 1 ? " has" : "s have"} a buyout, bid, or daily low outside the configured range. Suspicious purchase prices stay excluded from flips; outlier history stays excluded from reference prices.</p></>}
      {insufficientHistoryItemCount > 0 && <p className="price-anomaly-notice__evidence"><strong>Insufficient history:</strong> {insufficientHistoryItemCount.toLocaleString("en-US")} item{insufficientHistoryItemCount === 1 ? " has" : "s have"} fewer than three complete days of price history. They are not classified as normal and cannot qualify for history-based flip recommendations.</p>}
      {anomalyCount > 0 && <label className="price-anomaly-notice__toggle"><input type="checkbox" checked={showReviewed} onChange={(event) => setShowReviewed(event.target.checked)}/>{showReviewed ? "Hide" : "Show"} reviewed ({reviewedCount})</label>}
    </div>
    {visibleAnomalies.length > 0 && <ul>{visibleAnomalies.map((anomaly) => {
      const reviewed = reviewedItems.has(`${realm}:${anomaly.itemKey}`);
      return <li key={anomaly.itemKey} className={reviewed ? "price-anomaly-notice__item is-reviewed" : "price-anomaly-notice__item"}>
        <div className="price-anomaly-notice__item-heading"><Link to={`/items/${encodeURIComponent(anomaly.itemKey)}`}>{anomaly.name}</Link><span>{reviewed ? "Reviewed" : "Flagged"}</span></div>
        {anomaly.referencePriceCopper != null && <small>7-day median reference <Price copper={anomaly.referencePriceCopper}/> · {anomaly.historyDays} complete history days</small>}
        {anomaly.priceAnomalyType != null && anomaly.buyoutPriceCopper != null && <small>Buyout <Price copper={anomaly.buyoutPriceCopper}/> · {anomaly.priceAnomalyType === "LOW_PRICE" ? "low-price limit" : "high-price limit"} <Price copper={anomaly.priceAnomalyType === "LOW_PRICE" ? anomaly.lowThresholdCopper : anomaly.highThresholdCopper}/></small>}
        {anomaly.bidAnomalyType != null && <small>Next bid <Price copper={anomaly.bidPriceCopper}/> · high-price limit <Price copper={anomaly.highThresholdCopper}/></small>}
        {anomaly.historyAnomalyType != null && <small>{anomaly.excludedHistoryPointCount} daily low(s) excluded · {anomaly.historyAnomalyDay}: <Price copper={anomaly.historyAnomalyPriceCopper}/> · {anomaly.historyAnomalyType === "LOW_PRICE" ? "low-price limit" : "high-price limit"} <Price copper={anomaly.historyAnomalyType === "LOW_PRICE" ? anomaly.lowThresholdCopper : anomaly.highThresholdCopper}/></small>}
        <button type="button" className="price-anomaly-notice__review" onClick={() => toggleReviewed(anomaly.itemKey)}>{reviewed ? "Undo review" : "Mark reviewed"}</button>
      </li>;
    })}</ul>}
    {anomalyCount > anomalies.length && <small className="price-anomaly-notice__more">Showing {anomalies.length} of {anomalyCount} flagged items.</small>}
    <small className="price-anomaly-notice__footnote">Review status is saved in this browser only. It hides the notice entry; it does not change anomaly filtering.</small>
  </section>;
}
