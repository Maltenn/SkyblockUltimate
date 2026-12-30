package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.*;

/**
 * The three dyes that are more common in a SkyBlock year, two of them 2× and one 3×. Vincent's choice follows from the
 * year alone: the dyes of odd and of even places in a fixed list take turns, and the year is the seed of the shuffle.
 * Compared with the years on record: 45 of the 47 from 489 to 535 are the same, the last 18 without a gap. A dye that
 * is new in the game changes the list, so what Vincent's own menu says always wins, see {@link Dyes}.
 */
final class DyeYears {
    /** Until 488 the list was shorter. */
    static final int FIRST = 489;
    private static final int AHEAD = 60;
    private static final List<String> ORDER = List.of("Celeste", "Periwinkle", "Holly", "Brick Red", "Secret", "Sangria", "Celadon",
            "Pearlescent", "Midnight", "Necron", "Matcha", "Archfiend", "Bone", "Pelt", "Nadeshiko", "Frostbitten", "Iceberg", "Brass",
            "Dark Purple", "Treasure", "Flame", "Fossil", "Nyanza", "Wild Strawberry", "Livid", "Emerald", "Mythological", "Mocha",
            "Byzantium", "Jade", "Aquamarine", "Tentacle", "Cyclamen", "Dung", "Mango", "Carmine");

    /** @param times 2 or 3 */
    record Next(int year, int times) {}

    private DyeYears() {}

    /** The dyes of that year by name, each with 2 or 3. */
    static Map<String, Integer> of(int year) {
        if (year < FIRST) return Map.of();
        int seed = year - 1;
        var pool = new ArrayList<String>();
        for (int i = seed % 2; i < ORDER.size(); i += 2) pool.add(ORDER.get(i));
        Collections.shuffle(pool, new Random(seed));
        var chosen = new LinkedHashMap<String, Integer>();
        chosen.put(pool.get(0), 2);
        chosen.put(pool.get(2), 2);
        chosen.put(pool.get(1), 3);
        return Collections.unmodifiableMap(chosen);
    }

    /** The next year after that one in which the dye is chosen, empty for one Vincent never picks. */
    static Optional<Next> next(String name, int year) {
        if (!ORDER.contains(name)) return Optional.empty();
        for (int y = year + 1; y <= year + AHEAD; y++) {
            Integer times = of(y).get(name);
            if (times != null) return Optional.of(new Next(y, times));
        }
        return Optional.empty();
    }
}
