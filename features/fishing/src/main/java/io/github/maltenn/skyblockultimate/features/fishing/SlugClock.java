package io.github.maltenn.skyblockultimate.features.fishing;

/** When a bite can be a Slugfish: the bobber must have been in the lava long enough. */
final class SlugClock {
    enum State { WAIT, SKIP, READY, REEL }

    private SlugClock() {}

    /** 20 seconds, half with a level 100 Slug. Source: Skyblocker FishingHudWidget.java; the wiki names 20 and 10. */
    static long goal(int slugLevel) {
        return 200 - Math.clamp(slugLevel, 0, 100);
    }

    /** @param countdown tenths until the bite, or -1 while unknown */
    static State state(long elapsed, long goal, boolean biting, long countdown) {
        if (elapsed >= goal) return biting ? State.REEL : State.READY;
        return biting || countdown >= 0 && elapsed + countdown < goal ? State.SKIP : State.WAIT;
    }
}
