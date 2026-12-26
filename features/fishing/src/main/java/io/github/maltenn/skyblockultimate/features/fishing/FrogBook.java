package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.FrogCatalog.Frog;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    /** By frog: tiers known only from an item in the bag, which may be somebody else's catch. */
    private final Map<String, Long> unseen = new HashMap<>();

    /** By frog: the second frogs of "x2" lines. Nobody has shown that they count towards a certain tier. */
    private final Map<String, Long> doubled = new HashMap<>();

    void doubled(String key, long frogs) {
        doubled.put(key, Math.max(0, frogs));
    }

    long doubled(String key) {
        return doubled.getOrDefault(key, 0L);
    }

    void unseen(String key, long items) {
        unseen.put(key, Math.max(0, items));
    }

    long unseen(String key) {
        return unseen.getOrDefault(key, 0L);
    }

    /**
     * Catches until the tier is certain, at most; 0 when unknown. Only for a tier never caught: that a Gold frog starts
     * the count again, as a Gold fish does, is nowhere written.
     */
    long left(Frog frog, TrophyTier tier) {
        if (has(frog.key(), tier)) return 0;
        long catches = Arrays.stream(row(frog.key())).sum() - unseen(frog.key()) - doubled(frog.key());
        return TrophyPity.left(limit(frog, tier), Math.max(0, catches));
    }

    /** 50 and, since 0.28 (2026-12-08), 150; a Common Frog needs twice as many. */
    static long limit(Frog frog, TrophyTier tier) {
        return (tier == TrophyTier.GOLD ? 50 : 150) * (frog.key().equals("common_frog") ? 2 : 1);
    }

    record Pity(Frog frog, TrophyTier tier, long left) {
        String display() {
            return frog.name() + " " + TrophyPity.within(tier, left);
        }
    }

    Optional<Pity> pity() {
        Pity closest = null;
        for (Frog frog : FrogCatalog.all()) {
            if (mask(frog.key()) == 0) continue;
            for (var tier : TrophyPity.TIERS) {
                long left = left(frog, tier);
                if (left > 0 && (closest == null || left < closest.left())) closest = new Pity(frog, tier, left);
            }
        }
        return Optional.ofNullable(closest);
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
