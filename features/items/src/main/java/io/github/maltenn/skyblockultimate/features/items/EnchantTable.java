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
    // docs/game/items-gear.md, unverified.
    private static final Map<String, Integer> CAPS = new HashMap<>();
    private static final List<Integer> COMBAT = List.of(50000, 100000, 250000, 500000, 1000000,
            1500000, 2000000, 2500000, 3000000);
    static final Map<String, List<Integer>> MILESTONES = Map.of(
            "champion", COMBAT, "toxophilite", COMBAT,
            "absorb", List.of(1000, 5000, 25000, 100000, 300000, 1500000, 5000000, 25000000, 50000000),
            "compact", List.of(100, 500, 1500, 5000, 15000, 50000, 150000, 500000, 1000000),
            "cultivating", List.of(1000, 5000, 25000, 100000, 300000, 1500000, 5000000, 20000000, 100000000),
            "expertise", List.of(50, 100, 250, 500, 1000, 2500, 5500, 10000, 15000),
            "hecatomb", List.of(2, 5, 10, 20, 30, 40, 60, 80, 100));

    static {
        seed(10, "efficiency");
        seed(6, "Karma scuba sunder");
        seed(2, "frost_walker");
        seed(1, "smelting_touch");
    }

    private static void seed(int max, String names) {
        for (String id : names.split(" ")) CAPS.put(id, max);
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
