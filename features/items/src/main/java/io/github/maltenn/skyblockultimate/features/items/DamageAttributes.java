package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.features.items.DamageModel.Style;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the player's attributes do for damage and effective health, one more level of each included ({@code damage_attributes.tsv}). */
final class DamageAttributes {
    static final int MOST = 10;

    /**
     * @param group what an Echo makes stronger, empty for none
     * @param stat a stat, with {@code %} for percent of the player's own, or the group an Echo is for
     * @param against how often it counts: a number, a mob type, {@code -} for always
     * @param rarity of its shard, which says how many each level costs
     * @param hunting the Hunting level it needs
     */
    record Attribute(String shard, String name, String group, String stat, double each, String against, String style,
                     String rarity, int hunting) {
        double share(DamageTarget target, Style want) {
            if (!style.equals("-") && !style.equals(want.name().toLowerCase(java.util.Locale.ROOT))) return 0;
            if (against.equals("-")) return 1;
            return Character.isDigit(against.charAt(0)) || against.charAt(0) == '.' ? Double.parseDouble(against)
                    : target.share(against);
        }

        /** Shards from one level to another. */
        int shards(int from, int to) {
            int[] each = SHARDS.get(rarity);
            int sum = 0;
            for (int level = from; level < to; level++) sum += each[level];
            return sum;
        }
    }

    /** What each level costs, from the Attribute Menu (docs/game/guides/hunting.md). */
    private static final Map<String, int[]> SHARDS = Map.of("COMMON", new int[] {1, 3, 5, 6, 7, 8, 10, 14, 18, 24},
            "UNCOMMON", new int[] {1, 2, 3, 4, 5, 6, 7, 8, 12, 16}, "RARE", new int[] {1, 2, 3, 3, 4, 4, 5, 6, 8, 12},
            "EPIC", new int[] {1, 1, 2, 2, 3, 3, 4, 4, 5, 7}, "LEGENDARY", new int[] {1, 1, 1, 2, 2, 2, 3, 3, 4, 5});

    private static final List<Attribute> ALL = UpgradeTable.resource("damage_attributes.tsv").stream().map(line -> {
        String[] c = line.split("\t", -1);
        return new Attribute(c[0], c[1], c[2].equals("-") ? "" : c[2], c[3], Double.parseDouble(c[4]), c[5], c[6], c[7],
                Integer.parseInt(c[8]));
    }).toList();

    private DamageAttributes() {
    }

    static List<Attribute> all() {
        return ALL;
    }

    /** The levels that work now, by shard. An attribute that is switched off does nothing. */
    static Map<String, Integer> levels(AttributeLevels seen) {
        var levels = new HashMap<String, Integer>();
        seen.byShard().forEach((shard, level) -> {
            if (level.enabled() && level.level() > 0) levels.put(shard, level.level());
        });
        return levels;
    }

    /**
     * Everything the levels add for one kind of damage against one target, as {@link DamageModel} and {@link LifeModel} take it.
     *
     * @param stats the player's, for attributes that give a percentage of them
     */
    static Map<String, Double> gives(Map<String, Integer> levels, Style style, DamageTarget target, Map<String, Double> stats) {
        double echoes = 0;
        var echo = new HashMap<String, Double>();
        for (Attribute one : ALL) {
            if (one.group().equals("echo") && one.stat().equals("echo")) echoes += levels.getOrDefault(one.shard(), 0) * one.each() / 100;
        }
        for (Attribute one : ALL) {
            if (one.group().equals("echo") && !one.stat().equals("echo")) {
                echo.merge(one.stat(), levels.getOrDefault(one.shard(), 0) * one.each() / 100 * (1 + echoes), Double::sum);
            }
        }
        var more = new HashMap<String, Double>();
        for (Attribute one : ALL) {
            int level = levels.getOrDefault(one.shard(), 0);
            if (level == 0 || one.group().equals("echo")) continue;
            double amount = level * one.each() * (1 + echo.getOrDefault(one.group(), 0.0)) * one.share(target, style);
            if (one.stat().endsWith("%")) {
                String stat = one.stat().substring(0, one.stat().length() - 1);
                more.merge(stat, amount / 100 * stats.getOrDefault(stat, 0.0), Double::sum);
            } else {
                more.merge(one.stat(), amount, Double::sum);
            }
        }
        return more;
    }

    /** What changes when some levels do. */
    static Map<String, Double> change(Map<String, Integer> from, Map<String, Integer> to, Style style, DamageTarget target,
                                      Map<String, Double> stats) {
        var more = new HashMap<>(gives(to, style, target, stats));
        gives(from, style, target, stats).forEach((stat, amount) -> more.merge(stat, -amount, Double::sum));
        return more;
    }
}
