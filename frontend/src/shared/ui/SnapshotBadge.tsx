import type { SnapshotStatus } from "../../types";
import { formatDate } from "./format";

export function SnapshotBadge({ snapshot }: { snapshot: SnapshotStatus }) {
  const stale = snapshot.status === "ready" && snapshot.stale;
  return <span className={`snapshot-badge ${stale ? "snapshot-badge--stale" : ""}`}>
    <span className="status-dot" />
    {snapshot.status === "ready" ? `${stale ? "Stale · " : "Scan · "}${formatDate(snapshot.completedAt)}` : "No snapshot yet"}
  </span>;
}
