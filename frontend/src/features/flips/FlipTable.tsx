import { Link } from "react-router";
import type { FlipCandidate } from "../../types";
import { ItemIcon } from "../../shared/ui/ItemIcon";
import { ItemName } from "../../shared/ui/ItemName";
import { Price } from "../../shared/ui/Price";
import { formatRoi } from "../../shared/ui/format";
import { displayClassName, displaySubclassName } from "../../shared/ui/categoryLabels";
export function FlipTable({ flips, minimumRoi }: { flips: FlipCandidate[]; minimumRoi: number }) {
  return <div className="table-scroll"><table className="market-table flip-table"><thead><tr><th>Item</th><th className="numeric">Buyout</th><th className="numeric">Next bid</th><th className="numeric">Resell reference</th><th className="numeric">Profit / unit</th><th className="numeric">ROI</th><th className="numeric">Quantity</th></tr></thead><tbody>
    {flips.map((flip) => <tr key={flip.itemKey}><td><Link className="item-link" to={`/items/${encodeURIComponent(flip.itemKey)}`}><ItemIcon itemId={flip.itemId} iconFileId={flip.iconFileId} name={flip.name}/><span><ItemName name={flip.name} quality={flip.quality}/><small>{displayClassName(flip.classId, flip.className)} · {displaySubclassName(flip.classId, flip.subclassId, flip.subclassName)}</small></span></Link></td><td className="numeric"><PurchasePrice current={flip.currentBuyoutPriceCopper} maximum={flip.maximumPurchasePriceCopper} minimumRoi={minimumRoi}/></td><td className="numeric"><PurchasePrice current={flip.currentBidPriceCopper} maximum={flip.maximumPurchasePriceCopper} minimumRoi={minimumRoi}/></td><td className="numeric"><Price copper={flip.referencePriceCopper}/></td><td className="numeric"><Price copper={flip.expectedProfitCopper} tone="positive"/></td><td className="numeric"><span className="roi-pill">{formatRoi(flip.roi)}</span></td><td className="numeric">{flip.availableQuantity.toLocaleString("en-US")}</td></tr>)}
  </tbody></table></div>;
}

function PurchasePrice({ current, maximum, minimumRoi }: { current: number | null; maximum: number; minimumRoi: number }) {
  return <span className="purchase-price"><Price copper={current}/><small>Max at {formatRoi(minimumRoi)} ROI: <Price copper={maximum}/></small></span>;
}
