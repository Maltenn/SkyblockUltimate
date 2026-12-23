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

    private Budget() {
    }

    /** Every owner over a limit, in words; empty when all is well. */
    static List<String> over(Bench.Shares shares) {
        List<String> out = new ArrayList<>();
        LIMITS.forEach((work, limit) -> {
            long count = shares.counts().getOrDefault(work, 0L);
            for (CostMeter.Cost cost : shares.owners().getOrDefault(work, List.of())) {
                double micros = cost.nanos() / 1e3 / count;
                long bytes = cost.bytes() / count;
                if (micros > limit.micros() || bytes > limit.bytes()) {
                    out.add(String.format(Locale.ROOT, "%s, each \"%s\": %.1f us of %d, %,d bytes of %,d",
                            cost.owner(), work, micros, limit.micros(), bytes, limit.bytes()));
                }
            }
        });
        return out;
    }
}
