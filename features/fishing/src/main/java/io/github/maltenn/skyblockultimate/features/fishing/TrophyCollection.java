package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.TrophyCatalog.Fish;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class TrophyCollection {
    enum Rank {
        NONE, NOVICE, ADEPT, EXPERT, MASTER;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        TrophyTier required() {
            return TrophyTier.values()[ordinal() - 1];
        }
    }

    record Catch(boolean newTier, boolean newFish, long countAfter) {}
    record Pity(Fish fish, TrophyTier tier, long left) {
        String display() {
            return fish.name() + " " + TrophyPity.within(tier, left);
        }
    }

    private final Map<String, EnumMap<TrophyTier, Long>> counts = new HashMap<>();
    /** By fish: catches since the last Gold and since the last Diamond, as far as the mod knows. Never too many. */
    private final Map<String, long[]> since = new HashMap<>();
    /** By fish: whether this Gold or Diamond may have come after Odger was last read. */
    private final Map<String, boolean[]> fresh = new HashMap<>();
    private boolean keepBait = true;

    TrophyCollection() {
        for (Fish fish : TrophyCatalog.all()) {
            counts.put(fish.key(), new EnumMap<>(TrophyTier.class));
            since.put(fish.key(), new long[TrophyPity.TIERS.size()]);
            fresh.put(fish.key(), new boolean[TrophyPity.TIERS.size()]);
        }
    }

    Catch caught(String key, TrophyTier tier) {
        return caught(key, tier, 1);
    }

    /** One line in chat. For a certain tier it is one catch, also with "x2": nobody has shown that both count there. */
    Catch caught(String key, TrophyTier tier, long fish) {
        boolean first = total(key) == 0;
        long after = counts.get(key).merge(tier, fish, Long::sum);
        for (TrophyTier sure : TrophyPity.TIERS) {
            since(key, sure, sure == tier ? 0 : since(key, sure) + 1);
            if (sure == tier) fresh(key, sure, true);
        }
        return new Catch(after == fish, first, after);
    }

    /**
     * What Odger says replaces what was counted. The catches the mod missed came after he was last read, so they count
     * towards a tier that was not caught since then. After a Gold the mod saw they may have come before it, and a Gold
     * it did not see came at a time nobody knows: both add nothing.
     */
    boolean sync(String key, Map<TrophyTier, Long> tiers) {
        long before = total(key);
        var had = new long[]{count(key, TrophyTier.GOLD), count(key, TrophyTier.DIAMOND)};
        boolean changed = load(key, tiers);
        for (TrophyTier tier : TrophyPity.TIERS) {
            long now = count(key, tier);
            long own = had[TrophyPity.TIERS.indexOf(tier)];
            long missed = total(key) - before;
            if (now == own) since(key, tier, since(key, tier) + (fresh(key, tier) ? Math.min(0, missed) : missed));
            else since(key, tier, now == 0 ? total(key) : 0);
            fresh(key, tier, false);
        }
        return changed;
    }

    /** Saved counts, without a guess about the time since the last Gold and Diamond. */
    boolean load(String key, Map<TrophyTier, Long> tiers) {
        var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
        tiers.forEach((tier, n) -> {
            if (n > 0) row.put(tier, n);
        });
        return !row.equals(counts.put(key, row));
    }

    boolean has(String key, TrophyTier tier) {
        return count(key, tier) > 0;
    }

    long count(String key, TrophyTier tier) {
        return counts.get(key).getOrDefault(tier, 0L);
    }

    long total(String key) {
        long sum = 0;
        for (long n : counts.get(key).values()) sum += n;
        return sum;
    }

    long since(String key, TrophyTier tier) {
        return since.get(key)[TrophyPity.TIERS.indexOf(tier)];
    }

    void since(String key, TrophyTier tier, long catches) {
        since.get(key)[TrophyPity.TIERS.indexOf(tier)] = Math.max(0, catches);
    }

    boolean fresh(String key, TrophyTier tier) {
        return fresh.get(key)[TrophyPity.TIERS.indexOf(tier)];
    }

    void fresh(String key, TrophyTier tier, boolean caught) {
        fresh.get(key)[TrophyPity.TIERS.indexOf(tier)] = caught;
    }

    /** Catches of this fish until the tier is certain, at most; 0 when unknown. */
    long left(String key, TrophyTier tier) {
        return TrophyPity.left(limit(tier), since(key, tier));
    }

    static long limit(TrophyTier tier) {
        return tier == TrophyTier.GOLD ? 100 : 600;
    }

    long cells() {
        return counts.values().stream().mapToLong(Map::size).sum();
    }

    long fishFound() {
        return progress(Rank.NOVICE);
    }

    private boolean qualifies(String key, Rank rank) {
        for (TrophyTier tier : counts.get(key).keySet()) {
            if (tier.ordinal() >= rank.ordinal() - 1) return true;
        }
        return false;
    }

    long progress(Rank rank) {
        return counts.keySet().stream().filter(k -> qualifies(k, rank)).count();
    }

    long goal(Rank rank) {
        return rank == Rank.NOVICE ? 15 : 18;
    }

    Rank rank() {
        Rank earned = Rank.NONE;
        for (Rank rank : Rank.values()) {
            if (rank == Rank.NONE) continue;
            if (progress(rank) < goal(rank)) break;
            earned = rank;
        }
        return earned;
    }

    Rank next() {
        Rank rank = rank();
        return rank == Rank.MASTER ? Rank.NONE : Rank.values()[rank.ordinal() + 1];
    }

    List<Fish> missing(Rank rank, int limit) {
        if (rank == Rank.NONE) return List.of();
        return TrophyCatalog.all().stream().filter(f -> !qualifies(f.key(), rank))
                .sorted(Comparator.comparingDouble(Fish::baseChance).reversed().thenComparing(Fish::name))
                .limit(limit).toList();
    }

    /** The closest certain catch: of a tier still missing if there is one, else of any. */
    Optional<Pity> pity() {
        Pity missing = null;
        Pity any = null;
        for (Fish f : TrophyCatalog.all()) {
            for (TrophyTier tier : TrophyPity.TIERS) {
                long left = left(f.key(), tier);
                if (left == 0 || since(f.key(), tier) == 0) continue;
                if (any == null || left < any.left()) any = new Pity(f, tier, left);
                if (!has(f.key(), tier) && (missing == null || left < missing.left())) missing = new Pity(f, tier, left);
            }
        }
        return Optional.ofNullable(missing == null ? any : missing);
    }

    void keepBait(boolean enabled) {
        keepBait = enabled;
    }

    Optional<String> keep(String key) {
        if (!keepBait) return Optional.empty();
        String target = switch (key) {
            case "obfuscated_1" -> "obfuscated_2";
            case "obfuscated_2" -> "obfuscated_3";
            default -> null;
        };
        if (target == null) return Optional.empty();
        Rank next = next();
        if (next == Rank.NONE || qualifies(target, next)) return Optional.empty();
        return Optional.of("bait for " + TrophyCatalog.byKey(target).orElseThrow().name());
    }
}
