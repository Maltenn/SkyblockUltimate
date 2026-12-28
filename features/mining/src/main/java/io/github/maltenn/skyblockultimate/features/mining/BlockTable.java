package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Strengths and Breaking Power from docs/game/mining.md, Fandom snapshot 2026-12-14; gemstones as of
 * patch 0.27.3 from SkyHanni-REPO constants/Mining.json (c9d52b4). Which block stands for what on which island
 * comes from the NotEnoughUpdates item data repository (data/mining/block_table.LICENSE.txt).
 */
final class BlockTable {
    enum Category { STONE, ORE, MITHRIL, TITANIUM, GEMSTONE, GLACITE_METAL, GLACITE, OTHER }
    enum Confidence { DOCS, UNVERIFIED }

    record Row(String name, String vanillaId, Set<String> islands, boolean glacite, long strength,
               int breakingPower, int instantMultiplier, Category category, Optional<Gem.Type> gem,
               Confidence confidence, boolean instantDerived) {}

    private static final Set<String> EARLY = Set.of("mining_1", "mining_2");
    private static final Set<String> DEEP = Set.of("mining_3", "crystal_hollows", "mineshaft");
    private static final Set<String> HOLLOWS = Set.of("crystal_hollows");
    private static final Set<String> DWARVEN = Set.of("mining_3");
    private static final Set<String> STONES = Set.of("crystal_hollows", "mineshaft");
    private static final Set<String> METALS = Set.of("mining_3", "mineshaft");
    private static final Set<String> MINES = Set.of("mining_1", "mining_2", "mining_3", "crystal_hollows", "mineshaft");
    private static final Set<String> ALL = Set.of("mining_1", "mining_2", "mining_3", "crystal_hollows",
            "mineshaft", "combat_3", "crimson_isle");
    static final List<Row> ROWS = rows();
    private static final Map<String, List<Row>> INDEX = ROWS.stream().collect(Collectors.groupingBy(Row::vanillaId));

    private BlockTable() {}

    static Optional<Row> lookup(String vanillaId, String island, String area) {
        // Specific Glacite variants precede the ordinary cobblestone fallback.
        for (Row row : INDEX.getOrDefault(vanillaId, List.of())) {
            if (row.islands().contains(island) && (!row.glacite() || island.equals("mineshaft")
                    || MiningPatterns.GLACITE.compiled().matcher(area).matches())) return Optional.of(row);
        }
        return Optional.empty();
    }

    private static List<Row> rows() {
        var rows = new ArrayList<Row>();
        guess(rows, "Netherrack", Set.of("crimson_isle"), 8, 1, Category.STONE, "netherrack");
        guess(rows, "Stone", EARLY, 15, 1, Category.STONE, "stone");
        add(rows, "Hard Stone", STONES, 50, 4, Category.STONE,
                "stone", "black_terracotta", "gray_terracotta", "light_gray_terracotta", "light_gray_wool");
        // The grey blocks that are Mithril in the Dwarven Mines are plain rock here.
        add(rows, "Hard Stone", HOLLOWS, 50, 4, Category.STONE, "brown_terracotta", "gray_wool");
        // Both wikis: the dark tunnel walls are twice as strong as the rest.
        add(rows, "Hard Stone", HOLLOWS, 100, 4, Category.STONE, "cyan_terracotta");
        guess(rows, "Hard Stone", DWARVEN, 50, 4, Category.STONE, "stone");
        add(rows, "Tungsten", METALS, 5600, 9, Category.GLACITE_METAL, "clay", "cobblestone");
        add(rows, "Umber", METALS, 5600, 9, Category.GLACITE_METAL,
                "terracotta", "brown_terracotta", "red_sandstone", "smooth_red_sandstone");
        guess(rows, "Cobblestone", MINES, 20, 1, Category.STONE, "cobblestone");
        guess(rows, "End Stone", Set.of("combat_3"), 30, 1, Category.OTHER, "end_stone");
        add(rows, "Ender Node", Set.of("combat_3"), 500, 5, Category.OTHER, "purple_terracotta");
        add(rows, "Sulphur", Set.of("crimson_isle"), 500, 8, Category.ORE, "sponge");
        guess(rows, "Obsidian", Set.of("mining_1", "mining_2", "mining_3", "crystal_hollows",
                "mineshaft", "combat_3"), 500, 4, Category.OTHER, "obsidian");
        for (String mineral : List.of("Coal", "Copper", "Iron", "Lapis", "Gold", "Diamond", "Emerald", "Redstone", "Quartz")) {
            String id = mineral.toLowerCase(Locale.ROOT);
            int power = switch (id) {
                case "coal", "quartz" -> 1;
                case "copper", "iron", "lapis" -> 2;
                default -> 3;
            };
            guess(rows, mineral + " Ore", ALL, 30, power, Category.ORE,
                    id.equals("quartz") ? "nether_quartz_ore" : id + "_ore");
            boolean raw = id.equals("copper") || id.equals("iron") || id.equals("gold");
            // Golemforge and the new Deep Caverns (0.28). Blocks: Skyblocker PickobulusHelper.java. Strength as elsewhere.
            if (raw) guess(rows, "Pure " + mineral, Set.of("mining_1", "mining_2", "mining_3"), 600,
                    id.equals("copper") ? 2 : 3, Category.ORE, "raw_" + id + "_block");
            if (id.equals("copper")) continue;
            add(rows, "Pure " + mineral, switch (id) {
                case "gold" -> DEEP;
                case "iron", "quartz" -> DWARVEN;
                default -> Set.of("mining_3", "crystal_hollows");
            }, 600, 3, Category.ORE, id + "_block");
        }
        add(rows, "Gray Mithril", METALS, 500, 4, Category.MITHRIL, "gray_wool", "cyan_terracotta");
        add(rows, "Green Mithril", DEEP, 800, 4, Category.MITHRIL, "prismarine", "prismarine_bricks", "dark_prismarine");
        add(rows, "Blue Mithril", DEEP, 1500, 4, Category.MITHRIL, "light_blue_wool");
        add(rows, "Titanium", METALS, 2000, 5, Category.TITANIUM, "polished_diorite");
        add(rows, "Glacite", METALS, 6000, 9, Category.GLACITE, "packed_ice");
        gem(rows, Gem.Type.RUBY, "red", 2500, 6, DEEP);
        gem(rows, Gem.Type.AMBER, "orange", 3000, 7, DEEP);
        gem(rows, Gem.Type.JADE, "lime", 3000, 7, DEEP);
        gem(rows, Gem.Type.SAPPHIRE, "light_blue", 3000, 7, DEEP);
        gem(rows, Gem.Type.AMETHYST, "purple", 3000, 7, DEEP);
        gem(rows, Gem.Type.TOPAZ, "yellow", 3500, 8, DEEP);
        gem(rows, Gem.Type.JASPER, "magenta", 4000, 9, STONES);
        gem(rows, Gem.Type.OPAL, "white", 3000, 7, Set.of("mineshaft", "crimson_isle"));
        gem(rows, Gem.Type.ONYX, "black", 4000, 9, METALS);
        gem(rows, Gem.Type.AQUAMARINE, "blue", 4000, 9, METALS);
        gem(rows, Gem.Type.CITRINE, "brown", 4000, 9, METALS);
        gem(rows, Gem.Type.PERIDOT, "green", 4000, 9, METALS);
        return List.copyOf(rows);
    }

    private static void add(List<Row> rows, String name, Set<String> islands, long strength, int bp,
                            Category category, String... ids) {
        add(rows, name, islands, strength, bp, category, Confidence.DOCS, ids);
    }

    /** A mapping no source names for this island. The card says that it is an estimate. */
    private static void guess(List<Row> rows, String name, Set<String> islands, long strength, int bp,
                              Category category, String... ids) {
        add(rows, name, islands, strength, bp, category, Confidence.UNVERIFIED, ids);
    }

    private static void add(List<Row> rows, String name, Set<String> islands, long strength, int bp,
                            Category category, Confidence confidence, String... ids) {
        boolean derived = switch (category) {
            case STONE, ORE, OTHER -> false;
            default -> true;
        };
        for (String id : ids) {
            rows.add(new Row(name, "minecraft:" + id, islands,
                    category == Category.GLACITE_METAL && !id.equals("clay"), strength, bp,
                    category == Category.STONE ? 30 : 60, category, Optional.empty(), confidence, derived));
        }
    }

    private static void gem(List<Row> rows, Gem.Type type, String colour, long strength, int bp, Set<String> known) {
        var rest = new HashSet<>(Set.of("mining_3", "crystal_hollows", "mineshaft", "crimson_isle"));
        rest.removeAll(known);
        for (String suffix : List.of("_stained_glass", "_stained_glass_pane")) {
            String id = "minecraft:" + colour + suffix;
            rows.add(new Row(type.label(), id, known, false, strength, bp, 60, Category.GEMSTONE,
                    Optional.of(type), Confidence.DOCS, true));
            rows.add(new Row(type.label(), id, Set.copyOf(rest), false, strength, bp, 60, Category.GEMSTONE,
                    Optional.of(type), Confidence.UNVERIFIED, true));
        }
    }
}
