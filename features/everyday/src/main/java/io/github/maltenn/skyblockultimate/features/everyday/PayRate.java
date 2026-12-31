package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * What an hour of one activity brought the player.
 *
 * @param best the most that came in one go
 * @param middleDay coins an hour on the middle one of {@code days} days that had enough time
 */
record PayRate(double coins, double seconds, double best, double middleDay, int days) {
    /** Less than this says nothing about an hour. */
    static final double ENOUGH_SECONDS = 1800;
    static final double DAY_SECONDS = 1200;
    /** Days before the middle one means something. */
    static final int ENOUGH_DAYS = 3;

    enum Trust { YES, SHORT, ONE_FIND }

    Trust trust() {
        if (seconds < ENOUGH_SECONDS) return Trust.SHORT;
        return best > 0 && coins - best <= 0 ? Trust.ONE_FIND : Trust.YES;
    }

    /** Coins an hour, with the best find counted as a third of the whole at most: luck is no plan. */
    double perHour() {
        double rest = coins - best;
        return (rest + Math.min(best, Math.max(0, rest) / 2)) * 3600 / seconds;
    }

    double plainPerHour() {
        return coins * 3600 / seconds;
    }

    /** Whether the best find was cut for {@link #perHour}. */
    boolean cut() {
        return best > (coins - best) / 2;
    }

    double bestShare() {
        return coins <= 0 ? 0 : Math.min(1, best / coins);
    }

    /** Those with enough time, the best first. */
    static List<PayActivity> ranked(Map<PayActivity, PayRate> rates) {
        return rates.entrySet().stream().filter(e -> e.getValue().trust() == Trust.YES)
                .sorted(Comparator.comparingDouble((Map.Entry<PayActivity, PayRate> e) -> -e.getValue().perHour()))
                .map(Map.Entry::getKey).toList();
    }
}
