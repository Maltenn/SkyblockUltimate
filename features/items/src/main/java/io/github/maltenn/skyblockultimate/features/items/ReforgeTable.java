package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;

final class ReforgeTable {
    private ReforgeTable() {}

    record Reforge(String modifier, String name, Set<String> classes, Set<String> ids,
                   Optional<String> stone, OptionalInt mining, Map<Rarity, Map<String, Double>> stats,
                   Map<Rarity, Long> applyCost) {}

    private static final class Data {
        static final List<Reforge> ROWS = UpgradeTable.resource("reforges.tsv").stream()
                .map(ReforgeTable::parse).toList();
        static final Set<String> SPECIFIC = ROWS.stream().flatMap(row -> row.ids().stream())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private static Reforge parse(String line) {
        String[] cells = Arrays.copyOf(line.split("\t", -1), 13);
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
        if (cells[12] != null && !cells[12].isEmpty()) {
            for (String entry : cells[12].split(",")) {
                String[] pair = entry.split("=");
                costs.put(Rarity.valueOf(pair[0]), Long.valueOf(pair[1]));
            }
        }
        return new Reforge(cells[0], cells[1], specific ? Set.of() : types, specific ? types : Set.of(),
                Optional.of(cells[3]).filter(s -> !s.isEmpty()),
                cells[4].isEmpty() ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(cells[4])),
                Map.copyOf(stats), Map.copyOf(costs));
    }

    static List<Reforge> all() { return Data.ROWS; }

    static Optional<Reforge> byModifier(String modifier) {
        var stone = ReforgeStones.stone(modifier);
        return all().stream().filter(r -> r.modifier().equalsIgnoreCase(modifier)
                || r.name().equalsIgnoreCase(modifier) || stone.isPresent() && stone.equals(r.stone())).findFirst();
    }

    static List<Reforge> valid(SkyblockItem item) {
        if (item.pet().isPresent() || item.rarity().map(ReforgeTable::rollCost).orElse(0L) == 0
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
        String type = item.type();
        if (type.startsWith("DUNGEON ")) type = type.substring(8);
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
        return rarity == Rarity.SPECIAL || rarity == Rarity.VERY_SPECIAL ? Rarity.MYTHIC : rarity;
    }

    static Optional<Map<String, Double>> stats(Reforge row, Rarity rarity) {
        return Optional.ofNullable(row.stats().get(tier(rarity)));
    }

    static long rollCost(Rarity rarity) {
        return switch (rarity) {
            case COMMON -> 250;
            case UNCOMMON -> 500;
            case RARE -> 1000;
            case EPIC -> 2500;
            case LEGENDARY -> 5000;
            case MYTHIC -> 10000;
            case DIVINE -> 15000;
            case SPECIAL -> 25000;
            case VERY_SPECIAL -> 50000;
            default -> 0;
        };
    }
}
