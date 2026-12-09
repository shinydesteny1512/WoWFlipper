import type { CraftingProfession } from "../../types";

export function resolveProfessionSelection(professions: CraftingProfession[], search: URLSearchParams,
                                           savedSelection: number[] | null): number[] {
  const availableIds = new Set(professions.map((profession) => profession.id));
  if (search.get("configured") === "true") {
    return search.getAll("profession").map(Number).filter((id) => availableIds.has(id));
  }
  if (savedSelection !== null) return savedSelection.filter((id) => availableIds.has(id));
  return professions.map((profession) => profession.id);
}
