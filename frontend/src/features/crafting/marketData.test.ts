import { describe, expect, it } from "vitest";
import { formatSnapshotAge, getHistoryCoverage, isSnapshotStale } from "./marketData";

describe("crafting market data", () => {
  it("describes how much of the seven-day history window is available", () => {
    // given
    const historyDepths = [3, 5, 7];

    // when
    const coverage = historyDepths.map(getHistoryCoverage);

    // then
    expect(coverage).toEqual([
      { label: "Limited", days: 3 },
      { label: "Partial", days: 5 },
      { label: "Full", days: 7 },
    ]);
  });

  it("formats snapshot age and marks data stale after its configured age", () => {
    // given
    const now = Date.parse("2026-12-11T12:00:00Z");
    const observedAt = "2026-12-11T10:30:00Z";
    const staleAt = "2026-12-10T10:00:00Z";

    // when
    const age = formatSnapshotAge(observedAt, now);
    const fresh = isSnapshotStale(observedAt, 86_400, now);
    const stale = isSnapshotStale(staleAt, 86_400, now);

    // then
    expect(age).toBe("1h ago");
    expect(fresh).toBe(false);
    expect(stale).toBe(true);
  });
});
