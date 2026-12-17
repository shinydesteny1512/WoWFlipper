package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.domain.SnapshotExport.DailyPrice;
import com.example.wowflipper.snapshot.domain.SnapshotExport.BuyoutPriceLevel;
import com.example.wowflipper.snapshot.domain.SnapshotExport.SnapshotItem;
import com.example.wowflipper.snapshot.domain.SnapshotExport.CraftingProfession;
import com.example.wowflipper.snapshot.domain.SnapshotExport.CraftingRecipe;
import com.example.wowflipper.snapshot.domain.SnapshotExport.CraftingReagent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SnapshotExportMapper {
    public SnapshotExport fromLuaTable(Map<Object, Object> table) {
        List<SnapshotItem> items = new ArrayList<>();
        List<DailyPrice> dailyPrices = new ArrayList<>();
        List<CraftingProfession> professions = new ArrayList<>();

        for (Map<Object, Object> item : tables(table.get("items"), "items")) {
            String itemKey = string(item, "itemKey");
            long unitPriceCopper = longNumber(item, "unitPriceCopper");
            List<BuyoutPriceLevel> buyoutPriceLevels = tables(item.get("buyoutPriceLevels"), "buyoutPriceLevels").stream()
                    .map(level -> new BuyoutPriceLevel(longNumber(level, "unitBuyoutPriceCopper"),
                            longNumber(level, "totalBuyoutPriceCopper"), longNumber(level, "quantity")))
                    .toList();
            items.add(new SnapshotItem(
                    itemKey,
                    integer(item, "itemID"),
                    string(item, "name"),
                    integer(item, "classID"),
                    string(item, "className"),
                    integer(item, "subclassID"),
                    string(item, "subclassName"),
                    optionalInteger(item.get("quality")),
                    optionalLong(item.get("iconFileId"), "iconFileId"),
                    unitPriceCopper,
                    longNumber(item, "availableQuantity"),
                    item.containsKey("buyoutPriceCopper")
                            ? optionalLong(item.get("buyoutPriceCopper"), "buyoutPriceCopper") : unitPriceCopper,
                    optionalLong(item.get("bidPriceCopper"), "bidPriceCopper"),
                    buyoutPriceLevels
            ));

            for (Map<Object, Object> history : tables(item.get("history"), "history")) {
                dailyPrices.add(new DailyPrice(
                        itemKey,
                        LocalDate.parse(string(history, "day")),
                        longNumber(history, "minPriceCopper"),
                        longNumber(history, "maxPriceCopper"),
                        longNumber(history, "availableQuantity")
                ));
            }
        }

        for (Map<Object, Object> profession : tables(table.get("professions"), "professions")) {
            List<CraftingRecipe> recipes = new ArrayList<>();
            for (Map<Object, Object> recipe : tables(profession.get("recipes"), "recipes")) {
                List<CraftingReagent> reagents = tables(recipe.get("reagents"), "reagents").stream()
                        .map(reagent -> new CraftingReagent(integer(reagent, "itemID"), integer(reagent, "quantity")))
                        .toList();
                Object supported = recipe.get("supported");
                recipes.add(new CraftingRecipe(identifier(recipe, "recipeID"), string(recipe, "name"),
                        integer(recipe, "outputItemID"), integer(recipe, "outputQuantity"),
                        Boolean.TRUE.equals(supported), reagents));
            }
            professions.add(new CraftingProfession(integer(profession, "professionID"),
                    string(profession, "name"), recipes));
        }

        long epochSeconds = longNumber(table, "scanCompletedAt");
        return new SnapshotExport(
                integer(table, "schemaVersion"),
                string(table, "snapshotId"),
                string(table, "realm"),
                string(table, "gameBuild"),
                Instant.ofEpochSecond(epochSeconds),
                string(table, "scanType"),
                items,
                dailyPrices,
                professions
        );
    }

    private List<Map<Object, Object>> tables(Object value, String field) {
        if (value == null) return List.of();
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Export field '" + field + "' must be a table");
        }
        List<Map<Object, Object>> result = new ArrayList<>();
        map.entrySet().stream()
                .sorted(Comparator.comparingLong(entry -> numericKey(entry.getKey())))
                .forEach(entry -> {
                    if (!(entry.getValue() instanceof Map<?, ?> child)) {
                        throw new IllegalArgumentException("Export field '" + field + "' contains a non-table entry");
                    }
                    result.add(castMap(child));
                });
        return result;
    }

    private long numericKey(Object key) {
        return key instanceof Number number ? number.longValue() : Long.MAX_VALUE;
    }

    private Map<Object, Object> castMap(Map<?, ?> map) {
        return new java.util.LinkedHashMap<>(map);
    }

    private String string(Map<Object, Object> map, String field) {
        Object value = map.get(field);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Export field '" + field + "' must be a non-empty string");
        }
        return text;
    }

    private int integer(Map<Object, Object> map, String field) {
        long value = longNumber(map, field);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Export field '" + field + "' is outside the integer range");
        }
        return (int) value;
    }

    private long longNumber(Map<Object, Object> map, String field) {
        Object value = map.get(field);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Export field '" + field + "' must be numeric");
        }
        double doubleValue = number.doubleValue();
        long longValue = number.longValue();
        if (!Double.isFinite(doubleValue) || doubleValue != longValue) {
            throw new IllegalArgumentException("Export field '" + field + "' must be a whole number");
        }
        return longValue;
    }

    private String identifier(Map<Object, Object> map, String field) {
        Object value = map.get(field);
        if (value instanceof String text && !text.isBlank()) return text;
        if (value instanceof Number number && number.doubleValue() == number.longValue() && number.longValue() > 0) {
            return Long.toString(number.longValue());
        }
        throw new IllegalArgumentException("Export field '" + field + "' must be a positive ID");
    }

    private Integer optionalInteger(Object value) {
        if (value == null) return null;
        if (!(value instanceof Number number) || number.doubleValue() != number.longValue()) {
            throw new IllegalArgumentException("Export field 'quality' must be a whole number");
        }
        return number.intValue();
    }

    private Long optionalLong(Object value, String field) {
        if (value == null) return null;
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Export field '" + field + "' must be numeric");
        }
        double doubleValue = number.doubleValue();
        long longValue = number.longValue();
        if (!Double.isFinite(doubleValue) || doubleValue != longValue) {
            throw new IllegalArgumentException("Export field '" + field + "' must be a whole number");
        }
        return longValue;
    }
}
