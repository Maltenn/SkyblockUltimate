package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.core.CostMeter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The most one feature may cost each time something happens, on average over the recordings.
 *
 * <p>The bytes are the real check: they come out nearly the same on every machine, and wasteful
 * code shows in them. They are about twice what the costliest feature took when the budget was
 * made. The times only catch disasters (a runaway expression, a loop in a loop), because a busy
 * build machine is easily ten times slower; they are the fastest of several rounds ({@link Bench#shares}).
 */
final class Budget {
    record Limit(int micros, int bytes) {
    }

    /** By kind of work, as {@link Bench} names it. Joining and changing island happen on a loading screen. */
    static final Map<String, Limit> LIMITS = Map.ofEntries(
            Map.entry("tick", new Limit(60, 2_000)),
            Map.entry("frame after tick", new Limit(60, 1_000)),
            Map.entry("fact action bar", new Limit(60, 1_000)),
            Map.entry("fact entities", new Limit(700, 30_000)),
            Map.entry("fact chat, busy", new Limit(400, 16_000)),
            Map.entry("fact scoreboard", new Limit(200, 8_000)),
            Map.entry("fact tab list", new Limit(1_000, 35_000)),
            Map.entry("fact menu contents", new Limit(1_500, 200_000)),
            Map.entry("fact menu opened", new Limit(800, 35_000)),
            Map.entry("slots after tick", new Limit(150, 10_000)),
            Map.entry("tooltip", new Limit(150, 12_000)));

    /**
     * For the made-up {@link Scenes}. The bytes are a little above the costliest feature on 2026-12-23 without the
     * compiler's escape analysis, which is the most a slow machine can show; the times are about ten times normal.
     */
    static final Map<String, Limit> SCENES = Map.ofEntries(
            Map.entry("inventory change", new Limit(400, 18_000)),
            Map.entry("player slots", new Limit(150, 10_000)),
            Map.entry("player slots unchanged", new Limit(100, 500)),
            Map.entry("player slots, menu", new Limit(250, 11_000)),
            Map.entry("player slots, menu unchanged", new Limit(100, 500)),
            Map.entry("diana tick", new Limit(150, 2_500)),
            Map.entry("diana frame", new Limit(100, 5_500)),
            Map.entry("diana mobs", new Limit(250, 6_000)),
            Map.entry("diana inventory", new Limit(400, 18_000)),
            Map.entry("diana held item", new Limit(2_500, 52_000)),
            Map.entry("diana chat", new Limit(700, 23_000)),
            Map.entry("diana burrow", new Limit(700, 7_500)),
            Map.entry("diana spade", new Limit(2_500, 40_000)),
            Map.entry("diana prices", new Limit(600, 13_000)),
            Map.entry("rift tick", new Limit(60, 1_200)),
            Map.entry("rift frame", new Limit(100, 4_500)),
            Map.entry("rift mobs", new Limit(200, 6_500)),
            Map.entry("rift inventory", new Limit(400, 18_000)),
            Map.entry("rift time", new Limit(100, 1_000)),
            Map.entry("rift sidebar", new Limit(100, 2_000)),
            Map.entry("rift chat", new Limit(150, 2_500)));

    /** Work of one feature that already cost far more than the rest. Make it cheaper and drop its line; add none. */
    record Own(String work, String owner) {
    }

    static final Map<Own, Limit> OWN = Map.of(
            new Own("inventory change", "everyday.profile"), new Limit(700, 140_000),
            new Own("diana inventory", "everyday.profile"), new Limit(700, 140_000),
            new Own("diana frame", "everyday.pickup_log"), new Limit(200, 18_000),
            new Own("rift frame", "everyday.pickup_log"), new Limit(200, 18_000),
            new Own("player slots unchanged", "fishing.junk_books"), new Limit(150, 10_000),
            new Own("player slots, menu unchanged", "fishing.junk_books"), new Limit(150, 10_000));

    private Budget() {
    }

    /** Every owner over a limit, in words; empty when all is well. */
    static List<String> over(Bench.Shares shares) {
        List<String> out = new ArrayList<>();
        over(LIMITS, shares, out);
        over(SCENES, shares, out);
        return out;
    }

    private static void over(Map<String, Limit> limits, Bench.Shares shares, List<String> out) {
        limits.forEach((work, common) -> {
            long count = shares.counts().getOrDefault(work, 0L);
            for (CostMeter.Cost cost : shares.owners().getOrDefault(work, List.of())) {
                Limit limit = OWN.getOrDefault(new Own(work, cost.owner().toString()), common);
                double micros = cost.nanos() / 1e3 / count;
                long bytes = cost.bytes() / count;
                if (micros > limit.micros() || bytes > limit.bytes()) {
                    out.add(String.format(Locale.ROOT, "%s, each \"%s\": %.1f us of %d, %,d bytes of %,d",
                            cost.owner(), work, micros, limit.micros(), bytes, limit.bytes()));
                }
            }
        });
    }
}
