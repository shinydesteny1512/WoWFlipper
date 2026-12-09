import { describe, expect, it } from "vitest";
import { resolveProfessionSelection } from "./professionSelection";

const professions = [{ id: 164, name: "Blacksmithing" }, { id: 171, name: "Alchemy" }];

describe("crafting profession selection", () => {
  it("defaults to all discovered professions when no selection was saved", () => {
    // given
    const search = new URLSearchParams();

    // when
    const result = resolveProfessionSelection(professions, search, null);

    // then
    expect(result).toEqual([164, 171]);
  });

  it("keeps an explicitly empty selection empty", () => {
    // given
    const search = new URLSearchParams("configured=true");

    // when
    const result = resolveProfessionSelection(professions, search, [164]);

    // then
    expect(result).toEqual([]);
  });

  it("filters removed professions from saved selections", () => {
    // given
    const search = new URLSearchParams();

    // when
    const result = resolveProfessionSelection(professions, search, [171, 999]);

    // then
    expect(result).toEqual([171]);
  });
});
