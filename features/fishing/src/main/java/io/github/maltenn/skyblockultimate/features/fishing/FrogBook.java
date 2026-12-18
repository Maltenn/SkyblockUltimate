package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.FrogCatalog.Frog;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FrogBook {
    record Catch(boolean newTier, boolean newFrog, long countAfter) {}

    private final Map<String, Long> counts = new HashMap<>();

    long count(String key, TrophyTier tier) {
        return counts.getOrDefault(tier.counter(key), 0L);
    }

    boolean has(String key, TrophyTier tier) {
        return count(key, tier) > 0;
    }

    Catch caught(String key, TrophyTier tier) {
        boolean first = mask(key) == 0;
        long after = counts.merge(tier.counter(key), 1L, Long::sum);
        return new Catch(after == 1, first, after);
    }

    boolean found(String key, TrophyTier tier) {
        if (has(key, tier)) return false;
        counts.put(tier.counter(key), 1L);
        return true;
    }

    boolean sync(String key, Map<TrophyTier, Long> row) {
        if (row.size() != 4) return false;
        boolean changed = false;
        for (var tier : TrophyTier.values()) {
            long n = row.get(tier);
            changed |= count(key, tier) != n;
            counts.put(tier.counter(key), n);
        }
        return changed;
    }

    int mask(String key) {
        int bits = 0;
        for (var tier : TrophyTier.values()) if (has(key, tier)) bits |= 1 << tier.ordinal();
        return bits;
    }

    long cells() {
        return counts.values().stream().filter(n -> n > 0).count();
    }

    long total() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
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
