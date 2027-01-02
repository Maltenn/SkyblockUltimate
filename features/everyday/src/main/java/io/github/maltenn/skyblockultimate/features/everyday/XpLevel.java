package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Locale;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.TreeMap;
import java.util.stream.LongStream;

/** The level can lead the tab by one or more wraps while the widget catches up. */
final class XpLevel {
    private static final TreeMap<Long, String> UNLOCKS = new TreeMap<>();
    static {
        UNLOCKS.put(3L, "Community Shop");
        UNLOCKS.put(5L, "Garden and Wardrobe");
        UNLOCKS.put(6L, "Auto-pickup");
        UNLOCKS.put(7L, "Bazaar");
        UNLOCKS.put(10L, "Level ranking");
        UNLOCKS.put(12L, "Wizard Portal");
        UNLOCKS.put(25L, "Book of Progression");
        for (long n = 40; n <= 480; n += 40) UNLOCKS.put(n, "Level " + n + " prefix color");
    }

    private long level = -1;
    private OptionalLong progress = OptionalLong.empty();
    private OptionalLong needed = OptionalLong.empty();

    List<OptionalLong> onLevel(long number) {
        // The domain level pattern accepts arbitrarily long numbers. Keep the same
        // four-digit limit as the fraction reader before enumerating crossed levels.
        if (number <= level || number > 9999) return List.of();
        long previous = level;
        level = number;
        if (previous < 0) return List.of();
        // A tab rise can arrive first. Never compare the following gain with the old fraction.
        progress = needed = OptionalLong.empty();
        return LongStream.rangeClosed(previous + 1, level).mapToObj(OptionalLong::of).toList();
    }

    void seed(long number, long current, long target) {
        if (number < level) return;
        level = number;
        progress = OptionalLong.of(current);
        needed = OptionalLong.of(target);
    }

    List<OptionalLong> onGain(long amount, OptionalLong current, OptionalLong target) {
        boolean wrap = amount > 0 && current.isPresent() && current.getAsLong() < progress.orElse(0);
        progress = current;
        needed = target;
        if (!wrap) return List.of();
        if (level >= 0) level++;
        return List.of(level());
    }

    OptionalLong level() {
        return level < 0 ? OptionalLong.empty() : OptionalLong.of(level);
    }

    OptionalLong progress() {
        return progress;
    }

    OptionalLong toNext() {
        return progress.isPresent() && needed.isPresent()
                ? OptionalLong.of(needed.getAsLong() - progress.getAsLong()) : OptionalLong.empty();
    }

    Optional<String> nextUnlock() {
        var next = UNLOCKS.higherEntry(level);
        if (level < 0 || next == null || progress.isEmpty()) return Optional.empty();
        return Optional.of(next.getValue() + " in " + String.format(Locale.ROOT, "%,d", (next.getKey() - level) * 100 - progress.getAsLong()) + " XP");
    }
}
