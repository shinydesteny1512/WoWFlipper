export function formatMoney(copper: number | null | undefined): string {
  if (copper == null) return "—";
  const wholeCopper = Math.max(0, Math.round(copper));
  const gold = Math.floor(wholeCopper / 10_000);
  const silver = Math.floor((wholeCopper % 10_000) / 100);
  const remainingCopper = wholeCopper % 100;
  const parts: string[] = [];
  if (gold > 0) parts.push(`${gold.toLocaleString("en-US")} g`);
  if (silver > 0 || gold > 0) parts.push(`${silver} s`);
  parts.push(`${remainingCopper} k`);
  return parts.join(" ");
}

export function formatDate(value: string | undefined): string {
  if (!value) return "No scan yet";
  return new Intl.DateTimeFormat("en-US", { dateStyle: "medium", timeStyle: "short" })
    .format(new Date(value));
}

export function formatRoi(value: number | null): string {
  return value == null ? "—" : `${(value * 100).toFixed(1)}%`;
}
