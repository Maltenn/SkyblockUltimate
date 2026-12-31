package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;

/** Candy points for each reward of a Spooky Festival. The same on both wikis (Fandom, Spooky Festival, revision 623901); not checked live. */
enum SpookyBracket {
    WOOD("Wood", 100), STONE("Stone", 1_000), IRON("Iron", 1_500), GOLD("Gold", 1_750), DIAMOND("Diamond", 2_000),
    EMERALD("Emerald", 5_000);

    private static final SpookyBracket[] ALL = values();
    /** Spooky mobs come from 7 pm to 7 am. */
    private static final long DUSK = 19 * SkyblockCalendar.HOUR_SECONDS;
    private static final long DAWN = 7 * SkyblockCalendar.HOUR_SECONDS;

    private final String label;
    private final long points;

    SpookyBracket(String label, long points) {
        this.label = label;
        this.points = points;
    }

    String label() {
        return label;
    }

    long points() {
        return points;
    }

    /** The next one to reach, or null after the last. */
    static SpookyBracket after(long points) {
        for (var bracket : ALL) if (points < bracket.points) return bracket;
        return null;
    }

    /**
     * Seconds until the next night, below zero for what is left of this one, or null when none comes before the end.
     *
     * @param second   real time in seconds
     * @param festival seconds the festival still lasts
     */
    static Long night(long second, long festival) {
        long day = Math.floorMod(second - SkyblockCalendar.EPOCH_SECOND, SkyblockCalendar.DAY_SECONDS);
        if (day >= DAWN && day < DUSK) return DUSK - day < festival ? DUSK - day : null;
        long left = day < DAWN ? DAWN - day : SkyblockCalendar.DAY_SECONDS - day + DAWN;
        return -Math.min(left, festival);
    }
}
