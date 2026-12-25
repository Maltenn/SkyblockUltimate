package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.FrogCatalog.Frog;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FrogBook {
    record Catch(boolean newTier, boolean newFrog, long countAfter) {}

    private final Map<String, long[]> counts = new HashMap<>();

    private static final int TIERS = TrophyTier.values().length;
    private static final long[] NONE = new long[TIERS];

    /** By tier, to read only. */
    private long[] row(String key) {
        return counts.getOrDefault(key, NONE);
    }

    private long[] own(String key) {
        return counts.computeIfAbsent(key, k -> new long[TIERS]);
    }

    long count(String key, TrophyTier tier) {
        return row(key)[tier.ordinal()];
    }

    boolean has(String key, TrophyTier tier) {
        return count(key, tier) > 0;
    }

    Catch caught(String key, TrophyTier tier) {
        boolean first = mask(key) == 0;
        long after = ++own(key)[tier.ordinal()];
        return new Catch(after == 1, first, after);
    }

    boolean found(String key, TrophyTier tier) {
        if (has(key, tier)) return false;
        own(key)[tier.ordinal()] = 1;
        return true;
    }

    boolean sync(String key, Map<TrophyTier, Long> row) {
        if (row.size() != 4) return false;
        boolean changed = false;
        for (var tier : TrophyTier.values()) {
            long n = row.get(tier);
            changed |= count(key, tier) != n;
            own(key)[tier.ordinal()] = n;
        }
        return changed;
    }

    int mask(String key) {
        long[] row = counts.get(key);
        if (row == null) return 0;
        int bits = 0;
        long[] row = row(key);
        for (int i = 0; i < row.length; i++) if (row[i] > 0) bits |= 1 << i;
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
