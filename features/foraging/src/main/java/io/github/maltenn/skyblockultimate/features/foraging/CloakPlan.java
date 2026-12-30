package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.AttributePlan.Row;
import java.util.*;

/** Next reward, independent of whether the player has claimed it. Unknown quantities use -1. */
record CloakPlan(int target, int sweep, int missing, int ready, int buy, long coins, boolean partial,
                 int hunting, List<Row> shopping) {
    // Minecraft Wiki, David Hunterborough/UI, revision 856520 (2026-12-30).
    // Rarity increases at VI, XII, XVIII, XXIV and XXX.
    private static final int[] TARGETS = {
            2, 4, 6, 8, 10, 13, 16, 19, 22, 25, 29, 33, 37, 41, 45,
            50, 55, 60, 65, 70, 76, 82, 88, 94, 100, 110, 120, 130, 140, 150
    };

    static Optional<CloakPlan> next(long found) {
        if (found < 0) return Optional.empty();
        for (int i = 0; i < TARGETS.length; i++) {
            int target = TARGETS[i];
            if (found < target) return Optional.of(new CloakPlan(target, Math.min(5, 1 + i / 5),
                    target - (int) found, 0, -1, -1, false, 0, List.of()));
        }
        return Optional.empty();
    }

    private static final class Catalog {
        static final List<AttributeEntry> UNLOCKS = ShardCatalog.all().stream()
                .flatMap(shard -> shard.unlock().stream()).toList();
    }

    static Optional<CloakPlan> build(AttributeBook book, AttributeBook.Coverage coverage,
                                     AttributePlan plan, AttributePlan.Stock stock) {
        if (!coverage.complete()) return book.found().flatMap(total -> next(total.have()));
        var reward = next(plan.found());
        if (reward.isEmpty()) return reward;
        var candidates = new ArrayList<Row>();
        long unlocked = 0;
        for (var row : plan.byId().values()) {
            if (!row.entry().syphonable()) continue;
            if (row.entry().level() > 0) unlocked++;
            else candidates.add(row);
        }
        // Even a full page set can disagree with the summary while icons are loading.
        if (unlocked != plan.found()) return reward;
        if (coverage.advanced() == AttributeRead.Advanced.OFF || coverage.advanced() == AttributeRead.Advanced.LOCKED
                || coverage.advanced() == AttributeRead.Advanced.UNKNOWN && plan.all() > unlocked + candidates.size()) {
            for (var entry : Catalog.UNLOCKS) {
                if (!plan.byId().containsKey(entry.id())) candidates.add(stock.row(entry, 0));
            }
        }
        return reward.map(step -> step.choose(candidates, plan.pricing()));
    }

    private CloakPlan choose(List<Row> rows, boolean pricing) {
        if (rows.size() < missing) return this;
        rows.sort(Comparator.comparingInt(Row::hunting)
                .thenComparing(row -> !row.ready()).thenComparing(row -> !row.coming())
                .thenComparingDouble(row -> row.unit() > 0 ? row.unit() : Double.MAX_VALUE)
                .thenComparing(row -> row.entry().shard()));
        int available = 0, priced = 0;
        double sum = 0;
        var purchases = new ArrayList<Row>();
        for (var row : rows.subList(0, missing)) {
            if (row.hunting() > 0) break;
            if (row.ready()) available++;
            else if (!row.coming()) {
                purchases.add(row);
                if (row.unit() > 0) {
                    sum += row.unit();
                    priced++;
                }
            }
        }
        int required = rows.get(missing - 1).hunting();
        int count = purchases.size();
        long cost = required > 0 || !pricing || priced == 0 && count > 0 ? -1 : Math.round(sum);
        return new CloakPlan(target, sweep, missing, available, required > 0 ? -1 : count, cost,
                pricing && priced < count, required, List.copyOf(purchases));
    }
}
