package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

final class MobyProgress {
    static final String ID = "MOBY_DUCK";
    static final String EVOLVED = "MOBY_DUCK_COLLECTOR_EDITION";
    // Feesh MobyDuckProgress, SkyHanni EvolvingItems and Skyblocker EvolvingItemProgressTooltip agree.
    static final long SPAN = 300L * 3600;

    private MobyProgress() {}

    static OptionalLong seconds(SkyblockItem item) {
        if (!ID.equals(item.id())) return OptionalLong.empty();
        return OptionalLong.of(Math.max(0, item.number("seconds_held").orElse(0).longValue()));
    }

    static double percent(long held) {
        return 100.0 * Math.min(held, SPAN) / SPAN;
    }

    static String label(long held) {
        if (held >= SPAN) return "MAX";
        long tenths = held * 1000 / SPAN;
        return tenths < 100 ? tenths / 10 + "." + tenths % 10 + "%" : tenths / 10 + "%";
    }

    static long left(long held) {
        return Math.max(0, SPAN - held);
    }

    static String duration(long seconds) {
        return seconds < 60 ? "0m" : SkyblockCalendar.countdown(seconds / 60 * 60);
    }

    record Best(long held, int count) {}

    static Optional<Best> best(Map<Integer, SkyblockItem> slots) {
        long max = 0;
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            var item = slots.get(slot);
            if (item == null) continue;
            var held = seconds(item);
            if (held.isPresent()) {
                max = Math.max(max, held.getAsLong());
                count++;
            }
        }
        return count == 0 ? Optional.empty() : Optional.of(new Best(max, count));
    }
}
