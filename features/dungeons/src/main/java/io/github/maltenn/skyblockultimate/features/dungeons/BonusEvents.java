package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.EnumMap;
import java.util.List;

/** Per-run evidence. The injected clock follows game time, including replay jumps. */
final class BonusEvents {
    enum BonusEvent {
        MIMIC(2), PRINCE(1), BAT(1);

        final int points;

        BonusEvent(int points) {
            this.points = points;
        }

        boolean available(String floor) {
            // Prince and Bat on every floor is unverified.
            return floor != null && (this != MIMIC || switch (floor) {
                case "F6", "F7", "M6", "M7" -> true;
                default -> false;
            });
        }
    }

    /** Weakest first. */
    enum Source { INFERRED, PARTY, SEEN, HYPIXEL }

    private final RunClock clock;
    private final EnumMap<BonusEvent, Source> sources = new EnumMap<>(BonusEvent.class);
    private boolean hinted;

    BonusEvents(RunClock clock) {
        this.clock = clock;
    }

    boolean update(List<String> side) {
        if (!clock.update(side)) {
            return false;
        }
        sources.clear();
        hinted = false;
        return true;
    }

    Source source(BonusEvent event) {
        return sources.get(event);
    }

    /** Only the first report should notify, even when later evidence is stronger. */
    boolean report(BonusEvent event, Source source) {
        if (!clock.started() || !event.available(clock.floor())) {
            return false;
        }
        Source previous = sources.get(event);
        if (previous == null || source.compareTo(previous) > 0) {
            sources.put(event, source);
        }
        return previous == null;
    }

    boolean missing(double cleared, long threshold) {
        return clock.started() && BonusEvent.MIMIC.available(clock.floor())
                && !sources.containsKey(BonusEvent.MIMIC) && cleared >= threshold;
    }

    boolean firstHint(double cleared, long threshold) {
        if (hinted || !missing(cleared, threshold)) {
            return false;
        }
        hinted = true;
        return true;
    }

    int points() {
        int total = 0;
        for (BonusEvent event : sources.keySet()) {
            total += event.points;
        }
        return total;
    }
}
