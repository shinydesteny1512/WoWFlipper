import { formatMoney } from "./format";

export function Price({ copper, tone = "default" }: { copper: number | null | undefined; tone?: "default" | "positive" | "negative" }) {
  return <span className={`price price--${tone}`}>{formatMoney(copper)}</span>;
}
