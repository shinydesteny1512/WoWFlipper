import { describe, expect, it } from "vitest";
import { formatMoney, formatRoi } from "./format";

describe("market formatting", () => {
  it("formats copper as WoW gold, silver and copper", () => {
    expect(formatMoney(123_456)).toBe("12 g 34 s 56 k");
    expect(formatMoney(1_000_000)).toBe("100 g 0 s 0 k");
  });

  it("shows missing amounts clearly", () => {
    expect(formatMoney(undefined)).toBe("—");
    expect(formatRoi(null)).toBe("—");
  });

  it("formats return on investment with English decimal notation", () => {
    expect(formatRoi(0.125)).toBe("12.5%");
  });
});
