package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ReforgeFees;
import io.github.maltenn.skyblockultimate.api.estimate.ReforgeStones;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;

final class ReforgeTable {
    /** One basic reforge at a Blacksmith, whatever the item (patch 0.27.2, docs/game/guides/item-upgrades.md). */
    static final long ROLL_COST = 500;
    /** Every reforge needs this Mining level since patch 0.28; some stones ask for more. */
    static final int MINING = 5;

    private ReforgeTable() {}

    record Reforge(String modifier, String name, Set<String> classes, Set<String> ids,
                   Optional<String> stone, int mining, Map<Rarity, Map<String, Double>> stats,
                   Map<Rarity, Long> applyCost) {}

    private static final class Data {
        static final List<Reforge> ROWS = UpgradeTable.resource("reforges.tsv").stream()
                .map(ReforgeTable::parse).toList();
        static final Set<String> SPECIFIC = ROWS.stream().flatMap(row -> row.ids().stream())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private static Reforge parse(String line) {
        String[] cells = Arrays.copyOf(line.split("\t", -1), 12);
        boolean specific = cells[2].startsWith("ids:");
        var types = Set.of(cells[2].substring(specific ? 4 : 0).split("\\|"));
        var stats = new EnumMap<Rarity, Map<String, Double>>(Rarity.class);
        var costs = new EnumMap<Rarity, Long>(Rarity.class);
        for (int i = 5; i < 12; i++) {
            if (cells[i] == null || cells[i].isEmpty()) continue;
            var values = new LinkedHashMap<String, Double>();
            for (String entry : cells[i].split(",")) {
                String[] pair = entry.split("=");
                values.put(pair[0], Double.valueOf(pair[1]));
            }
            stats.put(Rarity.values()[i - 5], Collections.unmodifiableMap(values));
        }
        if (!cells[3].isEmpty()) {
            ReforgeFees.load().reforge(cells[1]).ifPresent(fee -> stats.keySet().forEach(rarity ->
                    fee.of(rarity).ifPresent(coins -> costs.put(rarity, coins))));
        }
        return new Reforge(cells[0], cells[1], specific ? Set.of() : types, specific ? types : Set.of(),
                Optional.of(cells[3]).filter(s -> !s.isEmpty()),
                cells[4].isEmpty() ? MINING : Math.max(MINING, Integer.parseInt(cells[4])),
                Map.copyOf(stats), Map.copyOf(costs));
    }

    static List<Reforge> all() { return Data.ROWS; }

    /** Whether an item has a reforge of its own. */
    static boolean specific(String id) {
        return Data.SPECIFIC.contains(id);
    }

    static Optional<Reforge> named(String name) {
        return all().stream().filter(r -> r.name().equals(name)).findFirst();
    }

    static Optional<Reforge> byModifier(String modifier) {
        var stone = ReforgeStones.stone(modifier);
        return all().stream().filter(r -> r.modifier().equalsIgnoreCase(modifier)
                || r.name().equalsIgnoreCase(modifier) || stone.isPresent() && stone.equals(r.stone())).findFirst();
    }

    static List<Reforge> valid(SkyblockItem item) {
        if (item.pet().isPresent() || item.rarity().filter(ReforgeTable::reforgeable).isEmpty()
                || item.type().endsWith("ACCESSORY")) return List.of();
        var types = classes(item);
        if (types.isEmpty() && !Data.SPECIFIC.contains(item.id()) && !canReforge(item)) {
            return List.of();
        }
        return all().stream().filter(r -> r.ids().contains(item.id())
                || !Collections.disjoint(types, r.classes())).toList();
    }

    private static boolean canReforge(SkyblockItem item) {
        var pattern = ReforgePatterns.CAN_REFORGE;
        for (String line : item.lore()) {
            if (ItemMatches.matches(pattern, line.strip(), pattern.examples().getFirst())) return true;
        }
        return false;
    }

    static Set<String> classes(SkyblockItem item) {
        String type = MissingUpgrades.plain(item.type());
        return switch (type) {
            case "SWORD", "LONGSWORD" -> Set.of("sword");
            case "GAUNTLET" -> Set.of("sword", "pickaxe");
            case "BOW", "SHORTBOW" -> Set.of("bow");
            case "HELMET", "CARNIVAL MASK" -> Set.of("armor", "helmet");
            case "CHESTPLATE" -> Set.of("armor", "chestplate");
            case "LEGGINGS", "BOOTS" -> Set.of("armor");
            case "NECKLACE", "GLOVES", "BRACELET" -> Set.of("equipment");
            case "CLOAK", "BELT" -> Set.of("equipment", type.toLowerCase(Locale.ROOT));
            case "PICKAXE", "DRILL" -> Set.of("pickaxe");
            case "AXE" -> Set.of("axe");
            case "HOE", "FARMING TOOL" -> Set.of("hoe");
            case "FISHING ROD" -> Set.of("rod");
            case "VACUUM" -> Set.of("vacuum");
            case "FISHING NET" -> Set.of("fishing_net");
            default -> Set.of();
        };
    }

    static Rarity tier(Rarity rarity) {
        return ReforgeFees.tier(rarity);
    }

    static Optional<Map<String, Double>> stats(Reforge row, Rarity rarity) {
        return Optional.ofNullable(row.stats().get(tier(rarity)));
    }

    private static boolean reforgeable(Rarity rarity) {
        return rarity.ordinal() <= Rarity.VERY_SPECIAL.ordinal();
    }
}
