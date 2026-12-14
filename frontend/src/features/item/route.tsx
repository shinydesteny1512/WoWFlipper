import { Link, useLoaderData } from "react-router";
import { api } from "../../api/client";
import type { MarketItem, PriceHistoryPoint } from "../../types";
import { ItemIcon } from "../../shared/ui/ItemIcon";
import { ItemName } from "../../shared/ui/ItemName";
import { Price } from "../../shared/ui/Price";
import { PriceHistoryChart } from "../../shared/ui/PriceHistoryChart";
import { formatDate } from "../../shared/ui/format";
import { displayClassName, displaySubclassName } from "../../shared/ui/categoryLabels";
export async function itemLoader({ params }: { params: Record<string, string | undefined> }) {
  const itemKey = params.itemKey;
  if (!itemKey) throw new Response("Item key is required", { status: 400 });
  const [item, history] = await Promise.all([api.item(itemKey), api.history(itemKey)]);
  return { item, history };
}

export function ItemPage() {
  const { item, history } = useLoaderData() as { item: MarketItem; history: PriceHistoryPoint[] };
  return <>
    <div className="eyebrow">{displayClassName(item.classId, item.className)} <span>›</span> {displaySubclassName(item.classId, item.subclassId, item.subclassName)}</div>
    <section className="item-heading"><div className="item-title"><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name} size="large"/><div><h1><ItemName name={item.name} quality={item.quality}/></h1><p>Item #{item.itemId} · Variant {item.itemKey}</p></div></div><Link to="/market" className="button button--quiet">← Back to market</Link></section>
    <section className="item-metrics"><div className="content-card"><span className="metric-label">Current lowest price</span><strong className="large-price"><Price copper={item.unitPriceCopper}/></strong><small>Last scanned {formatDate(item.scannedAt)}</small></div><div className="content-card"><span className="metric-label">Available quantity</span><strong>{item.availableQuantity.toLocaleString("en-US")}</strong><small>Units in the latest scan</small></div></section>
    <section className="content-card"><div className="section-heading"><div><div className="eyebrow">PRICE HISTORY</div><h2>Daily low prices</h2></div><span className="muted">Prices in gold, silver, and copper</span></div><PriceHistoryChart points={history}/></section>
  </>;
}
