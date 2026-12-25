package io.github.maltenn.skyblockultimate.features.everyday;

/**
 * What a skill level costs. Up to level 60 these are Hypixel's own numbers. Hypixel has no levels past a skill's
 * maximum: those follow the table players use elsewhere too, each level 600k dearer than the last and that step
 * doubling every ten levels, so a card must say that they are past the maximum.
 */
final class SkillLevels {
    static final int LAST = 60;
    static final int LIMIT = 200;
    private static final long[] COST = new long[LIMIT + 1];
    private static final long[] TOTAL = new long[LIMIT + 1];

    static {
        long[] known = {
            0, 50, 125, 200, 300, 500, 750, 1000, 1500, 2000, 3500,
            5000, 7500, 10000, 15000, 20000, 30000, 50000, 75000, 100000, 200000,
            300000, 400000, 500000, 600000, 700000, 800000, 900000, 1000000, 1100000, 1200000,
            1300000, 1400000, 1500000, 1600000, 1700000, 1800000, 1900000, 2000000, 2100000, 2200000,
            2300000, 2400000, 2500000, 2600000, 2750000, 2900000, 3100000, 3400000, 3700000, 4000000,
            4300000, 4600000, 4900000, 5200000, 5500000, 5800000, 6100000, 6400000, 6700000, 7000000
        };
        long step = 600_000;
        for (int level = 1; level <= LIMIT; level++) {
            if (level <= LAST) {
                COST[level] = known[level];
            } else {
                COST[level] = COST[level - 1] + step;
                if (level % 10 == 1 && level > LAST + 1) step *= 2; // 71 still costs the old step more, 72 the new one
            }
            TOTAL[level] = TOTAL[level - 1] + COST[level];
        }
    }

    private SkillLevels() {}

    /** All XP needed to be {@code level}. */
    static long total(int level) {
        return TOTAL[level];
    }

    /** XP from the level before to {@code level}. */
    static long cost(int level) {
        return COST[level];
    }

    /** The level this much XP is worth, whatever the skill's maximum is. */
    static int at(double xp) {
        int level = 0;
        while (level < LIMIT && xp >= TOTAL[level + 1]) level++;
        return level;
    }

    /** The level being worked on when Hypixel shows this need (1.5M is rounded to a tenth), or -1. */
    static int forNeed(double need) {
        double best = need >= 1e6 ? 50_000 : need >= 1e3 ? 50 : 0.5;
        int found = -1;
        for (int level = 1; level <= LAST; level++) {
            double off = Math.abs(need - COST[level]);
            if (off <= best) {
                best = off;
                found = level;
            }
        }
        return found;
    }
}
