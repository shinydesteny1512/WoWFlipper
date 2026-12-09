import { Link } from "react-router";
import type { MarketItem } from "../../types";
import { displayClassName, displaySubclassName } from "../../features/market/categoryLabels";
import { ItemIcon } from "./ItemIcon";
import { ItemName } from "./ItemName";
import { Price } from "./Price";

export function MarketTable({ items }: { items: MarketItem[] }) {
  if (!items.length) return <div className="empty-state">No items found for this selection.</div>;
  return <div className="table-scroll"><table className="market-table">
    <thead><tr><th>Item</th><th>Category</th><th className="numeric">Lowest price</th><th className="numeric">Available</th></tr></thead>
    <tbody>{items.map((item) => <tr key={item.itemKey}>
      <td><Link className="item-link" to={`/items/${encodeURIComponent(item.itemKey)}`}><ItemIcon itemId={item.itemId} iconFileId={item.iconFileId} name={item.name} /><span><ItemName name={item.name} quality={item.quality}/><small>#{item.itemId}</small></span></Link></td>
      <td><span className="category-cell">{displayClassName(item.classId, item.className)}<small>{displaySubclassName(item.classId, item.subclassId, item.subclassName)}</small></span></td>
      <td className="numeric"><Price copper={item.unitPriceCopper}/></td>
      <td className="numeric">{item.availableQuantity.toLocaleString("en-US")}</td>
    </tr>)}</tbody>
  </table></div>;
}
