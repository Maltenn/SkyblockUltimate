package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

/** One game-wide observation. Only a fresh countdown establishes a new sale. */
final class FireSaleBook {
    private FireSaleRead reading;
    private long seen;
    private Long recent;
    private final Set<String> watched = new HashSet<>();
    private final Set<String> low = new HashSet<>();

    boolean record(FireSaleRead next, long now) {
        expire(now);
        boolean started = reading != null && reading.starts().isPresent() && !next.stocks().isEmpty();
        if (next.starts().isPresent()) {
            watched.clear();
            low.clear();
            recent = null;
        }
        if (started) recent = now;
        reading = next;
        seen = now;
        return started;
    }

    FireSaleRead current(long now) {
        expire(now);
        return reading;
    }

    long age(long now) {
        return Math.max(0, now - seen);
    }

    private void expire(long now) {
        if (reading == null) return;
        var start = reading.starts().orElse(null);
        if (start == null ? age(now) >= 6 * 3600 : remaining(now) <= -start.step()) {
            reading = null;
            recent = null;
        }
    }

    long remaining(long now) {
        return reading.starts().orElseThrow().seconds() - age(now);
    }

    String countdown(long now) {
        long seconds = remaining(now);
        if (seconds <= 0) return "";
        int step = reading.starts().orElseThrow().step();
        long units = 1 + (seconds - 1) / step;
        return switch (step) {
            case 86400 -> "in ~" + units + "d";
            case 3600 -> "in ~" + units + "h";
            case 60 -> "in ~" + units + "m";
            default -> "in " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
        };
    }

    boolean happening(long now, long minutes) {
        if (reading == null) return false;
        var start = reading.starts().orElse(null);
        if (start != null) return start.step() <= 60 && remaining(now) > 0 && remaining(now) <= minutes * 60;
        return !reading.stocks().isEmpty() && recent != null && now - recent < 120;
    }

    boolean first(String item, boolean lowStock, long now) {
        if (!(lowStock ? low : watched).add(item)) return false;
        recent = now;
        return true;
    }
}
