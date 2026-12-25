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
            return fish.name() + (tier == TrophyTier.GOLD ? " Gold" : " Diamond") + " in " + left;
        }
    }

    private final Map<String, EnumMap<TrophyTier, Long>> counts = new HashMap<>();
    private boolean keepBait = true;

    TrophyCollection() {
        for (Fish fish : TrophyCatalog.all()) counts.put(fish.key(), new EnumMap<>(TrophyTier.class));
    }

    Catch caught(String key, TrophyTier tier) {
        boolean first = total(key) == 0;
        long after = counts.get(key).merge(tier, 1L, Long::sum);
        return new Catch(after == 1, first, after);
    }

    boolean sync(String key, Map<TrophyTier, Long> tiers) {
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

    Optional<Pity> pity() {
        Pity closest = null;
        for (Fish f : TrophyCatalog.all()) {
            long n = total(f.key());
            if (n == 0) continue;
            for (TrophyTier tier : List.of(TrophyTier.GOLD, TrophyTier.DIAMOND)) {
                long left = (tier == TrophyTier.GOLD ? 100 : 600) - n;
                if (!has(f.key(), tier) && left > 0 && (closest == null || left < closest.left())) {
                    closest = new Pity(f, tier, left);
                }
            }
        }
        return Optional.ofNullable(closest);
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
