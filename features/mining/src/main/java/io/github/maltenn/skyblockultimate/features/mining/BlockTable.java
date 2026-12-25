package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Strengths and Breaking Power from docs/game/mining.md, Fandom snapshot 2026-12-14; gemstones as of
 * patch 0.27.3 from SkyHanni-REPO constants/Mining.json (c9d52b4).
 */
final class BlockTable {
    enum Category { STONE, ORE, MITHRIL, TITANIUM, GEMSTONE, GLACITE_METAL, GLACITE, OTHER }
    enum Confidence { DOCS, UNVERIFIED }

    record Row(String name, String vanillaId, Set<String> islands, boolean glacite, long strength,
               int breakingPower, int instantMultiplier, Category category, Optional<Gem.Type> gem,
               Confidence confidence, boolean instantDerived) {}

    private static final Set<String> EARLY = Set.of("mining_1", "mining_2");
    private static final Set<String> DEEP = Set.of("mining_3", "crystal_hollows", "mineshaft");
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
        add(rows, "Netherrack", Set.of("crimson_isle"), 8, 1, Category.STONE, "netherrack");
        add(rows, "Stone", EARLY, 15, 1, Category.STONE, "stone");
        add(rows, "Hard Stone", DEEP, 50, 4, Category.STONE, "stone");
        add(rows, "Tungsten", METALS, 5600, 9, Category.GLACITE_METAL, "clay", "cobblestone");
        add(rows, "Umber", METALS, 5600, 9, Category.GLACITE_METAL,
                "terracotta", "brown_terracotta", "smooth_red_sandstone");
        add(rows, "Cobblestone", MINES, 20, 1, Category.STONE, "cobblestone");
        add(rows, "End Stone", Set.of("combat_3"), 30, 1, Category.OTHER, "end_stone");
        add(rows, "Obsidian", Set.of("mining_1", "mining_2", "mining_3", "crystal_hollows",
                "mineshaft", "combat_3"), 500, 4, Category.OTHER, "obsidian");
        for (String mineral : List.of("Coal", "Iron", "Lapis", "Gold", "Diamond", "Emerald", "Redstone", "Quartz")) {
            String id = mineral.toLowerCase(Locale.ROOT);
            int power = switch (id) {
                case "coal", "quartz" -> 1;
                case "iron", "lapis" -> 2;
                default -> 3;
            };
            add(rows, mineral + " Ore", ALL, 30, power, Category.ORE,
                    id.equals("quartz") ? "nether_quartz_ore" : id + "_ore");
            add(rows, "Pure " + mineral, Set.of("mining_3"), 600, 3, Category.ORE, id + "_block");
        }
        add(rows, "Gray Mithril", DEEP, 500, 4, Category.MITHRIL, "gray_wool", "cyan_terracotta");
        add(rows, "Green Mithril", DEEP, 800, 4, Category.MITHRIL, "prismarine", "prismarine_bricks", "dark_prismarine");
        add(rows, "Blue Mithril", DEEP, 1500, 4, Category.MITHRIL, "light_blue_wool");
        add(rows, "Titanium", DEEP, 2000, 5, Category.TITANIUM, "polished_diorite");
        add(rows, "Glacite", METALS, 6000, 9, Category.GLACITE, "packed_ice");
        gem(rows, Gem.Type.RUBY, "red", 2500, 6);
        gem(rows, Gem.Type.AMBER, "orange", 3000, 7);
        gem(rows, Gem.Type.JADE, "lime", 3000, 7);
        gem(rows, Gem.Type.SAPPHIRE, "light_blue", 3000, 7);
        gem(rows, Gem.Type.AMETHYST, "purple", 3000, 7);
        gem(rows, Gem.Type.TOPAZ, "yellow", 3500, 8);
        gem(rows, Gem.Type.JASPER, "magenta", 4000, 9);
        gem(rows, Gem.Type.OPAL, "white", 3000, 7);
        gem(rows, Gem.Type.ONYX, "black", 4000, 9);
        gem(rows, Gem.Type.AQUAMARINE, "blue", 4000, 9);
        gem(rows, Gem.Type.CITRINE, "brown", 4000, 9);
        gem(rows, Gem.Type.PERIDOT, "green", 4000, 9);
        return List.copyOf(rows);
    }

    private static void add(List<Row> rows, String name, Set<String> islands, long strength, int bp,
                            Category category, String... ids) {
        boolean documented = category == Category.MITHRIL || category == Category.GLACITE;
        boolean derived = documented || category == Category.GLACITE_METAL || category == Category.TITANIUM;
        for (String id : ids) {
            rows.add(new Row(name, "minecraft:" + id, islands,
                    category == Category.GLACITE_METAL && !id.equals("clay"), strength, bp,
                    category == Category.STONE ? 30 : 60, category, Optional.empty(),
                    documented ? Confidence.DOCS : Confidence.UNVERIFIED, derived));
        }
    }

    private static void gem(List<Row> rows, Gem.Type type, String colour, long strength, int bp) {
        for (String suffix : List.of("_stained_glass", "_stained_glass_pane")) {
            rows.add(new Row(type.label(), "minecraft:" + colour + suffix,
                    Set.of("mining_3", "crystal_hollows", "mineshaft", "crimson_isle"), false,
                    strength, bp, 60, Category.GEMSTONE, Optional.of(type), Confidence.UNVERIFIED, true));
        }
    }
}
