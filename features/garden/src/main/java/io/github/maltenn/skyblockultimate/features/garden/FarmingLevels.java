package io.github.maltenn.skyblockultimate.features.garden;

/** Standard skill costs indexed by the level being earned. */
final class FarmingLevels {
    private static final int[] COST = {
        0, 50, 125, 200, 300, 500, 750, 1000, 1500, 2000, 3500,
        5000, 7500, 10000, 15000, 20000, 30000, 50000, 75000, 100000, 200000,
        300000, 400000, 500000, 600000, 700000, 800000, 900000, 1000000, 1100000, 1200000,
        1300000, 1400000, 1500000, 1600000, 1700000, 1800000, 1900000, 2000000, 2100000, 2200000,
        2300000, 2400000, 2500000, 2600000, 2750000, 2900000, 3100000, 3400000, 3700000, 4000000,
        4300000, 4600000, 4900000, 5200000, 5500000, 5800000, 6100000, 6400000, 6700000, 7000000
    };

    static int cumulative(int level) {
        return java.util.Arrays.stream(COST, 0, level + 1).sum();
    }

    static int level(double needed) {
        // The domain normalizes suffixes. Match the nearest cost within half a displayed tenth.
        double tolerance = needed >= 1e6 ? 50000 : needed >= 1e3 ? 50 : 0.5;
        int result = -1;
        for (int i = 1; i < COST.length; i++) {
            double difference = Math.abs(needed - COST[i]);
            if (difference <= tolerance) {
                result = i - 1;
                tolerance = difference;
            }
        }
        return result;
    }

    static int parse(String level) {
        if (Character.isDigit(level.charAt(0))) return Integer.parseInt(level);
        String[] ones = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
        String[] tens = {"", "X", "XX", "XXX", "XL", "L", "LX"};
        for (int i = 1; i <= 60; i++) if (level.equals(tens[i / 10] + ones[i % 10])) return i;
        return -1;
    }
}
