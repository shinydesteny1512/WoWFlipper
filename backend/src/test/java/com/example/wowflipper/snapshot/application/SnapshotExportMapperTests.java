package com.example.wowflipper.snapshot.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SnapshotExportMapperTests {
    private final SnapshotExportMapper mapper = new SnapshotExportMapper();

    @Test
    void mapsBuyoutPriceLevels() {
        // given
        Map<Object, Object> level = Map.of(
                "unitBuyoutPriceCopper", 1_500L,
                "totalBuyoutPriceCopper", 4_500L,
                "quantity", 3L);
        Map<Object, Object> item = Map.ofEntries(
                Map.entry("itemKey", "2770"),
                Map.entry("itemID", 2770L),
                Map.entry("name", "Copper Ore"),
                Map.entry("classID", 7L),
                Map.entry("className", "Trade Goods"),
                Map.entry("subclassID", 7L),
                Map.entry("subclassName", "Metal & Stone"),
                Map.entry("unitPriceCopper", 1_500L),
                Map.entry("buyoutPriceCopper", 1_500L),
                Map.entry("availableQuantity", 3L),
                Map.entry("buyoutPriceLevels", Map.of(1L, level)));
        Map<Object, Object> export = Map.of(
                "schemaVersion", 1L,
                "snapshotId", "realm:build:scan",
                "realm", "Realm",
                "gameBuild", "16001",
                "scanCompletedAt", 1_797_000_000L,
                "scanType", "full",
                "items", Map.of(1L, item));

        // when
        var mapped = mapper.fromLuaTable(export);

        // then
        assertEquals(1, mapped.items().getFirst().buyoutPriceLevels().size());
        assertEquals(1_500L, mapped.items().getFirst().buyoutPriceLevels().getFirst().unitBuyoutPriceCopper());
        assertEquals(4_500L, mapped.items().getFirst().buyoutPriceLevels().getFirst().totalBuyoutPriceCopper());
        assertEquals(3L, mapped.items().getFirst().buyoutPriceLevels().getFirst().quantity());

    }

    @Test
    void acceptsOlderSchemaOneExportsWithoutPriceLevels() {
        // given
        Map<Object, Object> legacyItem = Map.ofEntries(Map.entry("itemKey", "2771"), Map.entry("itemID", 2771L),
                Map.entry("name", "Tin Ore"), Map.entry("classID", 7L), Map.entry("className", "Trade Goods"),
                Map.entry("subclassID", 7L), Map.entry("subclassName", "Metal & Stone"),
                Map.entry("unitPriceCopper", 2_000L), Map.entry("buyoutPriceCopper", 2_000L),
                Map.entry("availableQuantity", 1L));
        Map<Object, Object> legacyExport = Map.of("schemaVersion", 1L, "snapshotId", "realm:build:legacy",
                "realm", "Realm", "gameBuild", "16001", "scanCompletedAt", 1_797_000_000L,
                "scanType", "full", "items", Map.of(1L, legacyItem));

        // when
        var mapped = mapper.fromLuaTable(legacyExport);

        // then
        assertEquals(0, mapped.items().getFirst().buyoutPriceLevels().size());
    }
}
