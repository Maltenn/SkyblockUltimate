package io.github.maltenn.skyblockultimate.features.dungeons;

/**
 * Says once that the ultimate fits the moment. The game tells when it is ready and nobody tells when it is used, so after
 * one hint this waits for the next ready line.
 */
final class ClassHint {
    static final long SHOWN = 6_000;
    /** A Wish comes back sooner for each player below this (Fandom, Healer). */
    static final int WISH_PERCENT = 25;

    private String ready;
    private long since = -1;

    void ready(String ability) {
        ready = ability;
        since = -1;
    }

    boolean waiting() { return ready != null; }

    /** @param low teammates who are low; @param lowest their lowest health in percent, 100 when unknown */
    String next(DungeonClass cls, boolean boss, boolean burst, long low, long lowest, long now) {
        if (ready == null || cls == null) return null;
        boolean fits = switch (cls) {
            case HEALER -> ready.equals("Wish") && (low >= 2 || low == 1 && lowest <= WISH_PERCENT);
            case TANK -> ready.equals("Castle of Stone") && boss && low >= 1;
            case ARCHER -> (ready.equals("Rapid Fire") || ready.equals("Machine Gun Bow")) && burst;
            case BERSERK -> ready.equals("Ragnarok") && burst;
            case MAGE -> ready.equals("Thunderstorm") && burst;
        };
        if (fits && since < 0) since = now;
        if (since < 0) return null;
        if (fits && now - since < SHOWN) return "Use " + ready;
        ready = null;
        since = -1;
        return null;
    }
}
