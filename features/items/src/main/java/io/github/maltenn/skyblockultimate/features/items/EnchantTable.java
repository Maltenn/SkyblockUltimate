package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;

final class EnchantTable {
    enum Kind { NORMAL, ULTIMATE, STACKING }
    enum Grade { ULTIMATE, MAX, HIGH, TABLE, LOW, UNKNOWN }

    record Rule(String id, int max, int table, Kind kind, String confidence) {
        Grade grade(int level) {
            if (kind == Kind.ULTIMATE) return Grade.ULTIMATE;
            if (level >= max) return Grade.MAX;
            if (kind == Kind.STACKING || level == table) return Grade.TABLE;
            return level > table ? Grade.HIGH : Grade.LOW;
        }
    }

    // Top levels come from the books (EnchantBooks). These are only what the books lack or put lower: SkyHanni-REPO
    // constants/Enchants.json (MIT, notice in data/items/enchant_levels.LICENSE.txt). Counters of the stacking ones:
    // docs/game/items-gear.md. Cultivating got shorter in spring 2026 and Absorb with 0.27.1 (wiki, both pages);
    // SkyHanni-REPO still has Absorb's old one.
    private static final Map<String, Integer> CAPS = new HashMap<>();
    private static final List<Integer> COMBAT = List.of(50000, 100000, 250000, 500000, 1000000,
            1500000, 2000000, 2500000, 3000000);
    private static final List<Integer> LOGS_AND_CROPS = List.of(1000, 5000, 25000, 100000, 250000, 1000000, 2500000,
            10000000, 25000000);
    static final Map<String, List<Integer>> MILESTONES = Map.of(
            "champion", COMBAT, "toxophilite", COMBAT,
            "absorb", LOGS_AND_CROPS,
            "compact", List.of(100, 500, 1500, 5000, 15000, 50000, 150000, 500000, 1000000),
            "cultivating", LOGS_AND_CROPS,
            "expertise", List.of(50, 100, 250, 500, 1000, 2500, 5500, 10000, 15000),
            "hecatomb", List.of(2, 5, 10, 20, 30, 40, 60, 80, 100));

    static {
        seed(10, "efficiency");
        seed(6, "Karma scuba");
        seed(2, "frost_walker");
    }

    private static void seed(int max, String names) {
        for (String id : names.split(" ")) CAPS.put(id, max);
    }

    /**
     * Highest level two equal books reach at an Anvil, where the books ({@link EnchantBooks.Book#combine}) do not say it:
     * the ids Looting and Syphon had before, with the old end of the Enchantment Table (NotEnoughUpdates-REPO,
     * constants/enchants.json), and Ultimate Jerry, whose book names no item type (a single fact from its wiki page).
     */
    private static final Map<String, Integer> COMBINE = Map.of("looting", 3, "drain", 3, "ultimate_jerry", 5);
    /** Combine from VI to X only: the table ends at V, the Catacombs give VI to X (the books' own sources). */
    private static final Set<String> LATE = Set.of("feather_falling", "infinite_quiver");

    /** 0 when nothing says that two books of it make a higher one. */
    private static int combine(String key) {
        Integer own = COMBINE.get(key);
        return own != null ? own : EnchantBooks.load().find(key).map(EnchantBooks.Book::combine).orElse(0);
    }

    /** Whether a source says that two books of this level make the next one. */
    static boolean combines(String id, int level) {
        String key = id.toLowerCase(Locale.ROOT);
        if (LATE.contains(key)) return level >= 6 && level < 10;
        return level >= 1 && level < combine(key);
    }

    /** Where equal levels stop adding up, for the Anvil's forecast: the source's level, else the table's. */
    static int anvilTop(Rule rule) {
        int known = combine(rule.id().toLowerCase(Locale.ROOT));
        return known > 0 ? known : rule.kind() == Kind.ULTIMATE ? rule.max() : rule.table();
    }

    static Optional<Rule> rule(String id, String type, OptionalInt top) {
        Kind kind = Kind.NORMAL;
        int max = Math.max(CAPS.getOrDefault(id, 0), EnchantBooks.load().find(id).map(EnchantBooks.Book::top).orElse(0));
        if (id.startsWith("ultimate_")) {
            kind = Kind.ULTIMATE;
            max = switch (id) {
                case "ultimate_one_for_all" -> 1;
                case "ultimate_flowstate" -> 3;
                default -> 5;
            };
        } else if (MILESTONES.containsKey(id)) {
            kind = Kind.STACKING;
            max = 10;
        } else if (id.equals("efficiency") && !type.contains("PICKAXE") && !type.contains("DRILL")
                && !type.contains("GAUNTLET") && !type.contains("SHOVEL")) {
            max = 5;
        }
        boolean raised = top.orElse(0) > max;
        if (raised) max = top.getAsInt();
        if (max == 0) return Optional.empty();
        return Optional.of(new Rule(id, max, kind == Kind.STACKING ? 0 : Math.min(5, max),
                kind, raised ? "bazaar" : "unverified"));
    }

    static Grade classify(String id, int level, String itemType, OptionalInt bazaarTop) {
        return rule(id, itemType, bazaarTop).map(rule -> rule.grade(level)).orElse(Grade.UNKNOWN);
    }
}
