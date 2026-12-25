package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.FrogCatalog.Frog;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FrogBook {
    record Catch(boolean newTier, boolean newFrog, long countAfter) {}

    /** Catches of each frog by tier. */
    private final Map<String, long[]> counts = new HashMap<>();

    private long[] row(String key) {
        return counts.computeIfAbsent(key, k -> new long[TrophyTier.values().length]);
    }

    long count(String key, TrophyTier tier) {
        long[] row = counts.get(key);
        return row == null ? 0 : row[tier.ordinal()];
    }

    boolean has(String key, TrophyTier tier) {
        return count(key, tier) > 0;
    }

    Catch caught(String key, TrophyTier tier) {
        boolean first = mask(key) == 0;
        long after = ++row(key)[tier.ordinal()];
        return new Catch(after == 1, first, after);
    }

    boolean found(String key, TrophyTier tier) {
        if (has(key, tier)) return false;
        row(key)[tier.ordinal()] = 1;
        return true;
    }

    boolean sync(String key, Map<TrophyTier, Long> row) {
        if (row.size() != 4) return false;
        boolean changed = false;
        for (var tier : TrophyTier.values()) {
            long n = row.get(tier);
            changed |= count(key, tier) != n;
            row(key)[tier.ordinal()] = n;
        }
        return changed;
    }

    int mask(String key) {
        long[] row = counts.get(key);
        if (row == null) return 0;
        int bits = 0;
        for (int tier = 0; tier < row.length; tier++) if (row[tier] > 0) bits |= 1 << tier;
        return bits;
    }

    long cells() {
        return counts.values().stream().flatMapToLong(Arrays::stream).filter(n -> n > 0).count();
    }

    long total() {
        return counts.values().stream().flatMapToLong(Arrays::stream).sum();
    }

    long frogsFound() {
        return FrogCatalog.all().stream().filter(f -> mask(f.key()) != 0).count();
    }

    List<Frog> missing(int limit) {
        boolean unseen = frogsFound() < 12;
        return FrogCatalog.all().stream().filter(f -> unseen ? mask(f.key()) == 0 : mask(f.key()) != 15)
                .sorted(Comparator.comparingInt(f -> Integer.bitCount(mask(f.key())))).limit(limit).toList();
    }
}
