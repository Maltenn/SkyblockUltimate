package io.github.maltenn.skyblockultimate.bench;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * How slow the machine is while a round is played: a fixed piece of work, of the kind features do (text, maps, sorting),
 * timed again and again between theirs. No feature takes part in it, so a slow feature cannot raise its own limit.
 */
final class Pace {
    /** What the work takes on the machine the time limits were made on. */
    private static final double NORMAL_MICROS = 45;
    /** However slow the machine, a runaway expression or a loop in a loop is far beyond this. */
    static final double MOST = 6;
    private static final int WARM = 2_000;

    private static boolean warm;
    private static int kept;

    private final List<Long> nanos = new ArrayList<>();

    Pace() {
        for (int i = 0; !warm && i < WARM; i++) {
            work();
        }
        warm = true;
        sample();
    }

    void sample() {
        for (int i = 0; i < 3; i++) {
            long start = System.nanoTime();
            work();
            nanos.add(System.nanoTime() - start);
        }
    }

    /** How many times slower than normal; never below 1, so a fast machine does not get tighter limits. */
    double slowness() {
        long[] sorted = nanos.stream().mapToLong(Long::longValue).sorted().toArray();
        return slowness(sorted[sorted.length / 2] / 1e3);
    }

    static double slowness(double micros) {
        return Math.clamp(micros / NORMAL_MICROS, 1, MOST);
    }

    private static void work() {
        Map<String, Integer> seen = new HashMap<>();
        String[] words = new String[200];
        for (int i = 0; i < words.length; i++) {
            words[i] = ("Zombie " + i * 7919 % 1000 + "/200").toUpperCase(Locale.ROOT);
            seen.merge(words[i].substring(0, 9), 1, Integer::sum);
        }
        Arrays.sort(words, Comparator.comparing(String::length).thenComparing(Comparator.naturalOrder()));
        kept += seen.size() + words[0].length();
    }
}
