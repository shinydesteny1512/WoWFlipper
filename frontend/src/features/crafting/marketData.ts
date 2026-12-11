export interface HistoryCoverage {
  label: "Limited" | "Partial" | "Full";
  days: number;
}

export function getHistoryCoverage(historyDays: number): HistoryCoverage {
  const days = Math.max(0, Math.min(7, historyDays));
  if (days < 5) return { label: "Limited", days };
  if (days < 7) return { label: "Partial", days };
  return { label: "Full", days };
}

export function formatSnapshotAge(timestamp: string | null, now = Date.now()): string {
  if (!timestamp) return "Unknown age";
  const observedAt = Date.parse(timestamp);
  if (!Number.isFinite(observedAt)) return "Unknown age";

  const minutes = Math.max(0, Math.floor((now - observedAt) / 60_000));
  if (minutes < 1) return "Just now";
  if (minutes < 60) return `${minutes}m ago`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}h ago`;
  return `${Math.floor(hours / 24)}d ago`;
}

export function isSnapshotStale(timestamp: string | null, staleAfterSeconds: number, now = Date.now()): boolean {
  if (!timestamp || staleAfterSeconds < 0) return false;
  const observedAt = Date.parse(timestamp);
  return Number.isFinite(observedAt) && now - observedAt > staleAfterSeconds * 1_000;
}
