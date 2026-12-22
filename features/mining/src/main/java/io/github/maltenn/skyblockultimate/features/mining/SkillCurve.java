package io.github.maltenn.skyblockultimate.features.mining;

/** Standard skill XP required for each level, indexed by the level reached. */
final class SkillCurve {
    private static final int[] XP = {
            0, 50, 125, 200, 300, 500, 750, 1000, 1500, 2000, 3500,
            5000, 7500, 10000, 15000, 20000, 30000, 50000, 75000, 100000, 200000,
            300000, 400000, 500000, 600000, 700000, 800000, 900000, 1000000, 1100000, 1200000,
            1300000, 1400000, 1500000, 1600000, 1700000, 1800000, 1900000, 2000000, 2100000, 2200000,
            2300000, 2400000, 2500000, 2600000, 2750000, 2900000, 3100000, 3400000, 3700000, 4000000,
            4300000, 4600000, 4900000, 5200000, 5500000, 5800000, 6100000, 6400000, 6700000, 7000000
    };
    private static final int[] TOTAL = XP.clone();
    static {
        for (int i = 1; i < TOTAL.length; i++) TOTAL[i] += TOTAL[i - 1];
    }

    static int cumulative(int level) {
        return TOTAL[level];
    }

    static int levelForNeeded(double needed, double tolerance) {
        if (needed <= 0) return -1;
        int best = -1;
        for (int i = 1; i < XP.length; i++) {
            double diff = Math.abs(needed - XP[i]);
            if (diff <= tolerance && (best < 0 || diff < Math.abs(needed - XP[best]))) best = i;
        }
        return best;
    }
}
