package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Per-run evidence. The injected clock follows game time, including replay jumps. */
final class BonusEvents {
    enum BonusEvent {
        MIMIC(2), PRINCE(1), BAT(1);

        final int points;

        BonusEvent(int points) {
            this.points = points;
        }

        boolean available(String floor) {
            return floor != null && (this != MIMIC || switch (floor) {
                case "F6", "F7", "M6", "M7" -> true;
                default -> false;
            });
        }
    }

    /** Weakest first. */
    enum Source { INFERRED, PARTY, SEEN, HYPIXEL }

    private final RunClock clock;
    static final class Found {
        private final EnumMap<BonusEvent, Source> sources = new EnumMap<>(BonusEvent.class);
        private boolean hinted;
        private boolean ownBat;
        private final Set<String> batCalls = new HashSet<>();
    }

    /** One bat for each player, five for a full party (hypixelskyblock.minecraft.wiki, Dungeon Score, 2026-11-14). */
    private static final int MOST_BATS = 5;

    private Found found = new Found();

    BonusEvents(RunClock clock) {
        this.clock = clock;
    }

    boolean update(List<String> side) {
        if (!clock.update(side)) {
            return false;
        }
        found = new Found();
        return true;
    }

    /** The findings of this run, to go on with after a rejoin. */
    Found found() {
        return found;
    }

    void resume(Found kept) {
        found = kept;
    }

    Source source(BonusEvent event) {
        return found.sources.get(event);
    }

    /** Only the first report should notify, even when later evidence is stronger. */
    boolean report(BonusEvent event, Source source) {
        if (!clock.started() || !event.available(clock.floor())) {
            return false;
        }
        Source previous = found.sources.get(event);
        if (previous == null || source.compareTo(previous) > 0) {
            found.sources.put(event, source);
        }
        return previous == null;
    }

    /** A bat of the player counts by the server's line, one of a teammate by their call. */
    void bat(Source source, String player) {
        if (source == Source.HYPIXEL) found.ownBat = true;
        else if (found.batCalls.size() < MOST_BATS) found.batCalls.add(player);
    }

    /** {@code self} is empty while the player's name is unknown: then a call may be the echo of the own bat. */
    int bats(String self) {
        int calls = found.batCalls.size() - (found.batCalls.contains(self) ? 1 : 0);
        boolean own = found.ownBat || found.batCalls.contains(self);
        if (own && self.isEmpty() && calls > 0) calls--;
        return Math.min(MOST_BATS, calls + (own ? 1 : 0));
    }

    boolean missing(double cleared, long threshold) {
        return clock.started() && BonusEvent.MIMIC.available(clock.floor())
                && !found.sources.containsKey(BonusEvent.MIMIC) && cleared >= threshold;
    }

    boolean firstHint(double cleared, long threshold) {
        if (found.hinted || !missing(cleared, threshold)) {
            return false;
        }
        found.hinted = true;
        return true;
    }

    int points(String self) {
        int total = 0;
        for (BonusEvent event : found.sources.keySet()) {
            total += event == BonusEvent.BAT ? Math.max(1, bats(self)) : event.points;
        }
        return total;
    }
}
