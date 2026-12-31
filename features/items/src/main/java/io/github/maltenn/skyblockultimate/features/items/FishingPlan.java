package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Multiple-choice cover. One group per slot, enchantment or other mutually exclusive choice. */
record FishingPlan(List<Step> chosen, double cost, Gap left) {
    static final String SPEED = "fishing_speed";
    static final String CHANCE = "sea_creature_chance";

    // Festive can add 0.05 chance. Keep thousandths for fractional star gains too.
    static long units(double amount) {
        return Math.round(amount * 1000);
    }

    record Step(String id, SkyblockItem piece, String name, String how, long speed, long chance, double cost,
                boolean raisesRarity, Step afterRaise) {
        Step(String id, SkyblockItem piece, String name, String how, long speed, long chance, double cost) {
            this(id, piece, name, how, speed, chance, cost, false, null);
        }

        boolean priced() {
            return Double.isFinite(cost) && cost >= 0;
        }
    }

    record Gap(long speed, long chance, boolean raised) {
        Gap(long speed, long chance) {
            this(speed, chance, false);
        }

        long missing() {
            return Math.max(0, speed) + Math.max(0, chance);
        }

        Gap after(Step step, Gap reserve, boolean moreGems) {
            return new Gap(Math.max(reserve.speed, speed - step.speed), Math.max(reserve.chance, chance - step.chance),
                    moreGems && (raised || step.raisesRarity));
        }
    }

    private record Path(double cost, Step step, Path previous) {}

    static FishingPlan solve(Gap target, List<List<Step>> groups) {
        // Only discard surplus that no remaining replacement could spend.
        long speed = 0;
        long chance = 0;
        var reserves = new Gap[groups.size()];
        for (int i = groups.size() - 1; i >= 0; i--) {
            reserves[i] = new Gap(speed, chance);
            speed += Math.min(0, groups.get(i).stream().mapToLong(Step::speed).min().orElse(0));
            chance += Math.min(0, groups.get(i).stream().mapToLong(Step::chance).min().orElse(0));
        }
        Map<Gap, Path> states = Map.of(target, new Path(0, null, null));
        for (int i = 0; i < groups.size(); i++) {
            var next = new LinkedHashMap<Gap, Path>();
            Gap reserve = reserves[i];
            // Each piece's stone/rarity group immediately precedes its gem slots.
            boolean moreGems = i + 1 < groups.size() && !groups.get(i + 1).isEmpty() && !groups.get(i).isEmpty()
                    && groups.get(i + 1).getFirst().afterRaise != null
                    && groups.get(i + 1).getFirst().piece == groups.get(i).getFirst().piece;
            for (var entry : states.entrySet()) {
                Gap gap = entry.getKey();
                Path path = entry.getValue();
                Gap skip = new Gap(Math.max(reserve.speed, gap.speed), Math.max(reserve.chance, gap.chance), gap.raised && moreGems);
                next.merge(skip, path, (a, b) -> a.cost <= b.cost ? a : b);
                for (Step option : groups.get(i)) {
                    Step step = gap.raised && option.afterRaise != null ? option.afterRaise : option;
                    if (!step.priced() || option.afterRaise != null && step.speed <= 0) continue;
                    Gap to = gap.after(step, reserve, moreGems);
                    double cost = path.cost + step.cost;
                    Path old = next.get(to);
                    if (old == null || cost < old.cost) next.put(to, new Path(cost, step, path));
                }
            }
            states = next.size() > 512 ? prune(next) : next;
        }
        var best = Collections.min(states.entrySet(), Comparator
                .comparingLong((Map.Entry<Gap, Path> e) -> e.getKey().missing()).thenComparingDouble(e -> e.getValue().cost));
        var steps = new ArrayList<Step>();
        for (Path p = best.getValue(); p.step != null; p = p.previous) steps.add(p.step);
        Collections.reverse(steps);
        steps.sort(Comparator.comparingDouble(Step::cost));
        // A gem shown at its higher rarity follows the step that makes it so.
        for (var group : groups) {
            for (Step gem : group) {
                if (gem.afterRaise == null) continue;
                int at = steps.indexOf(gem.afterRaise);
                if (at < 0) continue;
                for (int j = at + 1; j < steps.size(); j++) {
                    if (steps.get(j).piece == gem.piece && steps.get(j).raisesRarity) {
                        steps.add(at, steps.remove(j));
                        break;
                    }
                }
            }
        }
        return new FishingPlan(List.copyOf(steps), best.getValue().cost, best.getKey());
    }

    /** In increasing cost order, keep only points with no earlier point at least as good in both stats. */
    private static Map<Gap, Path> prune(Map<Gap, Path> states) {
        var kept = new LinkedHashMap<Gap, Path>();
        var normal = new TreeMap<Long, Long>();
        var raised = new TreeMap<Long, Long>();
        states.entrySet().stream().sorted(Comparator.comparingDouble(e -> e.getValue().cost)).forEach(entry -> {
            Gap gap = entry.getKey();
            var frontier = gap.raised ? raised : normal;
            var better = frontier.floorEntry(gap.speed);
            if (better != null && better.getValue() <= gap.chance) return;
            var tail = frontier.tailMap(gap.speed);
            while (!tail.isEmpty() && tail.get(tail.firstKey()) >= gap.chance) tail.remove(tail.firstKey());
            frontier.put(gap.speed, gap.chance);
            kept.put(gap, entry.getValue());
        });
        return kept;
    }
}
