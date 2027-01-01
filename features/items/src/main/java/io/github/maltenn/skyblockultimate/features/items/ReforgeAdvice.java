package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ReforgeFees;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

final class ReforgeAdvice {
    private ReforgeAdvice() {}

    /** What the player has of Health and Defense now, the item included when they wear it. 0 Health: not known. */
    record Body(double health, double defense) {
        static final Body UNKNOWN = new Body(0, 0);

        boolean known() {
            return health > 0;
        }

        /** The Health that keeps this player alive as long as one more Defense does. */
        double defenseWorth() {
            return known() ? health / (100 + defense) : 1;
        }

        /** What a reforge is worth in Health: Health x (1 + Defense / 100) worked out, or one for one while nothing is known. */
        double worth(double moreHealth, double moreDefense) {
            return known() ? moreHealth + (health + moreHealth) * moreDefense / (100 + defense) : moreHealth + moreDefense;
        }
    }

    /**
     * @param diff what changes against the reforge on the item, without a part that is not known
     * @param extra what the stone does beyond that, empty for none
     */
    record Option(Reforge reforge, double score, double gain, Map<String, Double> diff, String extra,
                  OptionalDouble cost, List<String> needs, boolean allowed) {}

    static String autoFocus(Set<String> types) {
        if (types.contains("sword")) return "damage";
        if (types.contains("pickaxe")) return "mining_fortune";
        if (types.contains("axe")) return "foraging_fortune";
        if (types.contains("hoe") || types.contains("vacuum")) return "farming_fortune";
        if (types.contains("rod")) return "sea_creature_chance";
        return "damage";
    }

    static String focus(SkyblockItem item, String selected) {
        return selected.equals("auto") ? focusOf(ReforgeJobs.job(item), item) : selected;
    }

    static String focusOf(String job, SkyblockItem item) {
        return switch (job) {
            case "" -> autoFocus(ReforgeTable.classes(item));
            case "damage" -> "damage";
            case "mage" -> "intelligence";
            case "tank" -> "ehp";
            case "fishing" -> "sea_creature_chance";
            default -> job + "_fortune";
        };
    }

    static Optional<Reforge> current(SkyblockItem item) {
        return item.reforge().flatMap(modifier -> ReforgeFees.load().modifier(modifier)
                .flatMap(fee -> ReforgeTable.byModifier(fee.reforge())).or(() -> ReforgeTable.byModifier(modifier)));
    }

    static Optional<String> stoneId(Reforge row, Prices prices) {
        return row.stone().flatMap(prices::idForName)
                .or(() -> ReforgeFees.load().reforge(row.name()).map(ReforgeFees.Fee::stoneId));
    }

    static OptionalDouble price(Reforge row, Prices prices) {
        var id = stoneId(row, prices);
        if (id.isEmpty() || prices.valuation() == Valuation.NPC) return OptionalDouble.empty();
        var buy = prices.bazaarBuy(id.get());
        return buy.isPresent() ? buy : prices.lowestBin(id.get());
    }

    static OptionalDouble cost(Reforge row, Rarity rarity, Prices prices) {
        if (row.stone().isEmpty()) return OptionalDouble.of(ReforgeTable.ROLL_COST);
        var fee = row.applyCost().get(ReforgeTable.tier(rarity));
        var price = price(row, prices);
        return fee == null || price.isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(fee + price.getAsDouble());
    }

    static List<Option> rank(SkyblockItem item, String selected, Prices prices, boolean stonesOnly, boolean basicOnly) {
        return rank(item, selected, prices, OptionalLong.empty()).stream()
                .filter(o -> !stonesOnly || o.reforge.stone().isPresent())
                .filter(o -> !basicOnly || o.reforge.stone().isEmpty()).toList();
    }

    static List<Option> rank(SkyblockItem item, String selected, Prices prices, OptionalLong mining) {
        return rank(item, selected, prices, mining, OptionalInt.empty());
    }

    /** The stats a reforge gives, with the part that grows with the Catacombs level when that is known. */
    private static Map<String, Double> grown(Reforge row, Map<String, Double> flat, OptionalInt cata) {
        String stat = ReforgeJobs.bonus(row).map(ReforgeJobs.Bonus::stat).orElse("");
        if (stat.isEmpty() || cata.isEmpty()) return flat;
        var stats = new HashMap<>(flat);
        stats.merge(stat, (double) cata.getAsInt(), Double::sum);
        return stats;
    }

    /** The stat of a reforge that cannot be counted, empty for none. */
    private static String open(Reforge row, OptionalInt cata) {
        return cata.isPresent() ? "" : ReforgeJobs.bonus(row).map(ReforgeJobs.Bonus::stat).orElse("");
    }

    /** What one item is compared by. Options are worked out one at a time: a hover needs a few of the many. */
    static final class Scale {
        private final Rarity rarity;
        private final Prices prices;
        private final OptionalLong mining;
        private final OptionalInt known;
        private final Map<String, Double> old;
        private final String unknown;
        private final List<String> keys;
        /** Only where Health and Defense count together, {@code null} for one stat or stats that add up. */
        private final Body body;

        /** @param cata the player's Catacombs level; the one the item itself was counted with wins */
        Scale(SkyblockItem item, String focus, Prices prices, OptionalLong mining, OptionalInt cata) {
            this(item, focus, prices, mining, cata, Body.UNKNOWN);
        }

        Scale(SkyblockItem item, String focus, Prices prices, OptionalLong mining, OptionalInt cata, Body body) {
            this.body = focus.equals("ehp") ? body : null;
            this.prices = prices;
            this.mining = mining;
            rarity = item.rarity().orElseThrow();
            var own = ReforgeJobs.cata(item);
            known = own.isPresent() ? own : cata;
            var current = current(item);
            old = current.flatMap(r -> ReforgeTable.stats(r, rarity).map(flat -> grown(r, flat, known))).orElse(Map.of());
            unknown = current.map(r -> open(r, known)).orElse("");
            keys = switch (focus) {
                case "damage" -> List.of("strength", "crit_damage");
                case "ehp" -> List.of("health", "defense");
                default -> List.of(focus);
            };
        }

        private double worth(Map<String, Double> stats) {
            return body.worth(stats.getOrDefault("health", 0.0), stats.getOrDefault("defense", 0.0));
        }

        Option option(Reforge row) {
            var stats = ReforgeTable.stats(row, rarity).map(flat -> grown(row, flat, known));
            var needs = new ArrayList<String>();
            if (stats.isEmpty()) {
                needs.add(rarity == Rarity.DIVINE ? "no stats at Divine" : "Requires " +
                        String.join("/", row.stats().keySet().stream().sorted().map(Rarity::display).toList()));
            }
            boolean blocked = mining.orElse(Long.MAX_VALUE) < row.mining();
            if (blocked || row.stone().isPresent()) needs.add("Mining " + row.mining() + (blocked ? " required" : ""));
            needs.add(row.stone().isPresent() ? "stone" : "Blacksmith");
            double score = 0, gain = 0;
            var diff = new LinkedHashMap<String, Double>();
            for (String key : keys) {
                double value = stats.orElse(Map.of()).getOrDefault(key, 0.0);
                double delta = value - old.getOrDefault(key, 0.0);
                score += value;
                gain += delta;
                if (delta != 0 && !key.equals(unknown) && !key.equals(open(row, known))) diff.put(key, delta);
            }
            if (body != null) {
                score = worth(stats.orElse(Map.of()));
                gain = score - worth(old);
            }
            return new Option(row, score, gain, Collections.unmodifiableMap(diff),
                    ReforgeJobs.bonus(row).filter(b -> b.stat().isEmpty() || known.isEmpty())
                            .map(ReforgeJobs.Bonus::text).orElse(""), cost(row, rarity, prices),
                    List.copyOf(needs), stats.isPresent() && !blocked);
        }
    }

    static List<Option> rank(SkyblockItem item, String selected, Prices prices, OptionalLong mining, OptionalInt cata) {
        return rank(item, selected, prices, mining, cata, Body.UNKNOWN);
    }

    static List<Option> rank(SkyblockItem item, String selected, Prices prices, OptionalLong mining, OptionalInt cata, Body body) {
        var rows = ReforgeTable.valid(item);
        if (rows.isEmpty()) return List.of();
        var scale = new Scale(item, focus(item, selected), prices, mining, cata, body);
        var options = new ArrayList<Option>();
        for (var row : rows) options.add(scale.option(row));
        options.sort(order(item, selected.equals("auto")));
        return List.copyOf(options);
    }

    /** The best first, and what costs less first when two are equal. */
    static Comparator<Option> order(SkyblockItem item, boolean auto) {
        var rarity = item.rarity().orElseThrow();
        boolean rod = auto && item.type().endsWith("FISHING ROD");
        return Comparator.comparing(Option::allowed).reversed()
                .thenComparing(Comparator.comparingDouble(Option::score).reversed())
                .thenComparingDouble(o -> rod ? -ReforgeTable.stats(o.reforge, rarity).orElse(Map.of())
                        .getOrDefault("fishing_speed", 0.0) : 0)
                .thenComparingDouble(o -> o.cost.orElse(Double.POSITIVE_INFINITY))
                .thenComparing(o -> o.reforge.name());
    }

    static OptionalDouble expectedRolls(SkyblockItem item, Reforge target) {
        if (target.stone().isPresent()) return OptionalDouble.empty();
        var basics = ReforgeTable.valid(item).stream().filter(r -> r.stone().isEmpty()
                && ReforgeTable.stats(r, item.rarity().orElseThrow()).isPresent()).toList();
        return basics.contains(target) ? OptionalDouble.of(basics.size()) : OptionalDouble.empty();
    }
}
