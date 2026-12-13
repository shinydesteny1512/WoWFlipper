import { Link } from "react-router";
import { Fragment, useState } from "react";
import type { MarketItem, MarketItemGroup } from "../../types";
import { displayClassName, displaySubclassName } from "../../features/market/categoryLabels";
import { ItemIcon } from "./ItemIcon";
import { ItemName } from "./ItemName";
import { Price } from "./Price";

export function MarketTable({ items, groups }: { items: MarketItem[]; groups?: MarketItemGroup[] }) {
  const [expandedGroups, setExpandedGroups] = useState<Set<number>>(() => new Set());
  const groupedView = groups !== undefined;
  if (groupedView ? !groups.length : !items.length) {
    return <div className="empty-state">No items found for this selection.</div>;
  }
  return <div className="table-scroll"><table className="market-table">
    <thead><tr><th>Item</th><th>Category</th><th className="numeric">Lowest price</th><th className="numeric">Available</th></tr></thead>
    {groupedView
      ? <tbody>{groups.map((group) => {
        const expanded = expandedGroups.has(group.itemId);
        const representative = group.variants[0];
        if (!representative) return null;
        return <Fragment key={group.itemId}>
          <tr className="market-group-row">
            <td><Link className="item-link" to={`/items/${encodeURIComponent(representative.itemKey)}`}><ItemIcon itemId={group.itemId} iconFileId={group.iconFileId} name={group.name}/><span><ItemName name={group.name} quality={group.quality}/><small>#{group.itemId}{group.variants.length > 1 ? ` · ${group.variants.length} variants` : ""}</small></span></Link>
              {group.variants.length > 1 && <button className="variant-toggle" type="button" aria-expanded={expanded} aria-label={`${expanded ? "Hide" : "Show"} ${group.variants.length} variants for ${group.name}`} onClick={() => setExpandedGroups((current) => {
                const next = new Set(current);
                if (next.has(group.itemId)) next.delete(group.itemId); else next.add(group.itemId);
                return next;
              })}>{expanded ? "Hide variants" : "Show variants"}</button>}</td>
            <td><span className="category-cell">{displayClassName(group.classId, group.className)}<small>{displaySubclassName(group.classId, group.subclassId, group.subclassName)}</small></span></td>
            <td className="numeric"><Price copper={group.lowestPriceCopper}/></td>
            <td className="numeric">{group.availableQuantity.toLocaleString("en-US")}</td>
          </tr>
          {expanded && group.variants.map((item) => <tr className="market-variant-row" key={item.itemKey}>
            <td><Link className="item-link" to={`/items/${encodeURIComponent(item.itemKey)}`}><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name}/><span><ItemName name={item.name} quality={item.quality}/><small>{item.itemKey}</small></span></Link></td>
            <td><span className="category-cell">{displayClassName(item.classId, item.className)}<small>{displaySubclassName(item.classId, item.subclassId, item.subclassName)}</small></span></td>
            <td className="numeric"><Price copper={item.unitPriceCopper}/></td>
            <td className="numeric">{item.availableQuantity.toLocaleString("en-US")}</td>
          </tr>)}
        </Fragment>;
      })}</tbody>
      : <tbody>{items.map((item) => <tr key={item.itemKey}>
        <td><Link className="item-link" to={`/items/${encodeURIComponent(item.itemKey)}`}><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name} /><span><ItemName name={item.name} quality={item.quality}/><small>#{item.itemId}</small></span></Link></td>
        <td><span className="category-cell">{displayClassName(item.classId, item.className)}<small>{displaySubclassName(item.classId, item.subclassId, item.subclassName)}</small></span></td>
        <td className="numeric"><Price copper={item.unitPriceCopper}/></td>
        <td className="numeric">{item.availableQuantity.toLocaleString("en-US")}</td>
      </tr>)}</tbody>}
  </table></div>;
}
