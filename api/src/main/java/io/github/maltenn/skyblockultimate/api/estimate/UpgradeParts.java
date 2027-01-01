package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/** Reads only installed upgrades. A missing catalog name is still a part, with no quote. */
@Experimental
public final class UpgradeParts {
    private UpgradeParts() {}

    @Experimental
    public record Result(List<Part> parts) {
        public double coins(String group) {
            double total = 0;
            for (Part part : parts) {
                if (part.group().equals(group)) total += part.coins();
            }
            return total;
        }

        public double coins() {
            return parts.stream().filter(p -> !p.group().equals("cosmetic")).mapToDouble(Part::coins).sum();
        }

        public int unpriced() {
            return (int) parts.stream().filter(p -> !p.priced() && !p.group().equals("cosmetic")).count();
        }
    }

    private static final Result EMPTY = new Result(List.of());

    public static Result of(SkyblockItem item, Prices prices) {
        if (item.pet().isPresent()) return EMPTY;
        List<Part> parts = new ArrayList<>();
        item.reforge().ifPresent(modifier -> reforge(item, modifier, prices, parts));
        int level = item.enchantments().getOrDefault("efficiency", 0);
        int built = Math.max(5, ValueWeights.load().freeLevel(item.id(), "efficiency"));
        if (level > built && (item.type().endsWith("PICKAXE") || item.type().endsWith("DRILL"))) {
            parts.add(part("mods", "Silex", prices.idForName("Silex").orElse(""), Math.min(5, level - built), prices));
        }
        if (!item.attributes().isEmpty()) {
            for (var row : UpgradeTable.load().rows()) {
                Object value = row.value(item);
                if (value != null) read(row, value, prices, parts);
            }
        }
        return parts.isEmpty() ? EMPTY : new Result(List.copyOf(parts));
    }

    /** The stone and what applying it cost. Blacksmith reforges have neither and add nothing. */
    private static void reforge(SkyblockItem item, String modifier, Prices prices, List<Part> parts) {
        var known = ReforgeFees.load().modifier(modifier);
        if (known.isEmpty()) {
            ReforgeStones.stone(modifier).ifPresent(stone -> parts.add(part("reforge",
                    Part.name(modifier) + " (" + stone + ")",
                    ReforgeStones.stoneId(modifier, prices).orElse(""), 1, prices)));
            return;
        }
        var fee = known.get();
        parts.add(part("reforge", fee.reforge() + " (" + fee.stone() + ")",
                prices.idForName(fee.stone()).orElse(fee.stoneId()), 1, prices));
        item.rarity().map(fee::of).filter(OptionalLong::isPresent).ifPresent(coins ->
                parts.add(new Part("reforge", EstimateFormat.coins(coins.getAsLong()) + " to apply", "", 1,
                        OptionalDouble.of(coins.getAsLong()), "")));
    }

    private static Part part(String group, String label, String id, int count, Prices prices) {
        return new Part(group, label, id, count, PartPrice.of(id, prices));
    }

    private static void read(UpgradeTable.Row row, Object value, Prices prices, List<Part> parts) {
        switch (row.read()) {
            case "count", "flag" -> {
                int count = number(value, row.read().equals("flag"));
                if (count <= 0) return;
                if (row.max() > 0) count = Math.min(count, row.max());
                String id = row.item().startsWith("id:") ? row.item().substring(3)
                        : prices.idForName(row.item()).orElse("");
                parts.add(part(row.group(), row.label(), id, count, prices));
            }
            case "rune" -> {
                if (!(value instanceof Map<?, ?> runes)) return;
                for (var entry : runes.entrySet()) {
                    int level = number(entry.getValue(), false);
                    String name = key(entry.getKey());
                    if (level <= 0 || name.isEmpty()) continue;
                    String rune = name.endsWith("_RUNE") ? name : name + "_RUNE";
                    parts.add(part(row.group(), Part.name(rune) + " " + EstimateFormat.roman(level),
                            rune + ";" + level, 1, prices));
                }
            }
            case "item_ids", "map_item_ids" -> {
                Iterable<?> values;
                if (value instanceof Map<?, ?> map) values = map.values();
                else if (value instanceof List<?> list) values = list;
                else values = List.of(value);
                var ids = new LinkedHashSet<String>();
                for (Object candidate : values) {
                    String id = key(candidate);
                    if (id.isEmpty() || !ids.add(id)) continue;
                    parts.add(part(row.group(), Part.name(id), id, 1, prices));
                    if (ids.size() == row.max()) break;
                }
            }
            case "booster_tiers" -> {
                if (value instanceof Map<?, ?> tiers) {
                    tiers.forEach((kind, tier) -> booster(row, key(kind), number(tier, false), prices, parts));
                } else if (value instanceof List<?> kinds) {
                    // Before 2026 the item kept a plain list, when each booster had one tier.
                    for (Object kind : kinds) booster(row, key(kind), 1, prices, parts);
                }
            }
            case "item_id", "template" -> {
                String key = key(value);
                if (key.isEmpty()) return;
                String id = row.read().equals("template") ? row.item().replace("{value}", key) : key;
                parts.add(part(row.group(), Part.name(id), id, 1, prices));
            }
            default -> throw new IllegalStateException(row.read());
        }
    }

    /** Tier 2 is an upgrade on top of tier 1 ({@code Uncommon Sweep Booster Upgrade}), so every tier was paid for. */
    private static void booster(UpgradeTable.Row row, String kind, int tier, Prices prices, List<Part> parts) {
        if (kind.isEmpty()) return;
        var rarities = Rarity.values();
        for (int i = 0; i < Math.min(tier, row.max()); i++) {
            // Hypixel's item list names the first tier without its rarity, except for the Hunting Wisdom one.
            String id = kind + "_BOOSTER" + (i == 0 && !kind.equals("HUNTING_WISDOM") ? "" : "_" + rarities[i]);
            parts.add(part(row.group(), Part.name(id), id, 1, prices));
        }
    }

    private static String key(Object value) {
        if (!(value instanceof String text)) return "";
        String id = text.strip().toUpperCase(Locale.ROOT);
        if (id.equals("FALSE") || id.equals("TRUE") || id.equals("NONE")) return "";
        boolean letter = false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (c >= 'A' && c <= 'Z') letter = true;
            else if (c != '_' && c != '-' && !Character.isDigit(c)) return "";
        }
        return letter ? id : "";
    }

    public static int number(Object value, boolean flag) {
        if (Boolean.TRUE.equals(value)) return 1;
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) && d == Math.rint(d) ? (int) d : 0;
        }
        if (value instanceof String s) {
            String text = s.strip();
            if (text.isEmpty() || text.equalsIgnoreCase("false")) return 0;
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException other) {
                return flag || text.equalsIgnoreCase("true") ? 1 : 0;
            }
        }
        if (flag && (value instanceof List<?> l && !l.isEmpty() || value instanceof Map<?, ?> m && !m.isEmpty())) {
            return 1;
        }
        return 0;
    }
}
