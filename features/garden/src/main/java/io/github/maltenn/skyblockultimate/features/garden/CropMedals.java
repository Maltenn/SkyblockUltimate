package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.*;

/**
 * The best Jacob's contest medal per crop: 0 for none, 1 for Bronze to 5 for Diamond. A crop that was never read is
 * not in here, so nothing is said about it.
 */
record CropMedals(Map<String, Integer> best) {
    static final ValueKey<CropMedals> KEY = ValueKey.of("garden.crop_medals", CropMedals.class);
    static final List<String> NAMES = List.of("none", "bronze", "silver", "gold", "platinum", "diamond");

    CropMedals {
        best = Map.copyOf(best);
    }

    static int rank(ContestRead.Bracket bracket) {
        return ContestRead.Bracket.values().length - bracket.ordinal();
    }

    /** Anita's list is all a player ever won. Contests read since can only add to it. */
    static CropMedals of(Map<String, Integer> list, Map<String, Integer> contests) {
        var best = new HashMap<>(list);
        contests.forEach((crop, rank) -> best.computeIfPresent(FortuneRead.canonical(crop), (name, old) -> Math.max(old, rank)));
        return new CropMedals(best);
    }

    OptionalInt of(String crop) {
        Integer rank = best.get(FortuneRead.canonical(crop));
        return rank == null ? OptionalInt.empty() : OptionalInt.of(rank);
    }

    /** Crops whose best medal is below this one. */
    List<String> below(int rank) {
        return best.entrySet().stream().filter(e -> e.getValue() < rank).map(Map.Entry::getKey).sorted().toList();
    }
}
