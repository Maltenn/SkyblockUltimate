package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.combat.FightClock.Fight;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.StringJoiner;

/**
 * {@code fights_} counts every timed fight. The times have keys of their own since 2026-12-30: before, a fight ran
 * from the sidebar's line to the kill message, about two seconds too long, so the old times are not compared.
 */
record FightRecords(Tracker tracker) {
    private static final String BEST = "boss_best_", TIMED = "boss_timed_", MILLIS = "boss_ms_";
    private static final long LIMIT = 30 * 60_000L;

    enum Kind { FIRST, RECORD, SLOWER, PARTIAL }
    record Outcome(Kind kind, Optional<Best> previous, long gap) {}
    record Best(long millis, long epochMillis) {
        static Optional<Best> parse(String label) {
            int split = label.indexOf(';');
            if (split <= 0) return Optional.empty();
            try {
                long ms = Long.parseLong(label.substring(0, split));
                long date = Long.parseLong(label.substring(split + 1));
                if (ms < 0 || ms > LIMIT || date < 0) return Optional.empty();
                return Optional.of(new Best(ms, date));
            } catch (NumberFormatException ignored) {
                return Optional.empty();
            }
        }
    }

    private static String suffix(Tier tier) {
        return tier.line().type + "_" + tier.number();
    }

    Optional<Best> best(Tier tier) {
        return tracker.label(BEST + suffix(tier)).flatMap(Best::parse);
    }

    long fights(Tier tier) {
        return (long) tracker.total("fights_" + suffix(tier));
    }

    double average(Tier tier) {
        double count = tracker.total(TIMED + suffix(tier));
        return count <= 0 ? 0 : tracker.total(MILLIS + suffix(tier)) / count;
    }

    Outcome record(Fight fight, long epochMillis) {
        Tier tier = fight.tier();
        var previous = best(tier);
        long ms = fight.millis();
        if (!fight.clean() || ms < 0 || ms > LIMIT || epochMillis < 0) {
            return new Outcome(Kind.PARTIAL, previous, 0);
        }
        String key = suffix(tier);
        tracker.add("fights_" + key, 1);
        tracker.add(TIMED + key, 1);
        tracker.add(MILLIS + key, ms);
        long gap = previous.map(old -> ms - old.millis()).orElse(0L);
        if (previous.isPresent() && gap >= 0) return new Outcome(Kind.SLOWER, previous, gap);
        tracker.setLabel(BEST + key, ms + ";" + epochMillis);
        return new Outcome(previous.isEmpty() ? Kind.FIRST : Kind.RECORD, previous, gap);
    }

    /** The fastest whole quest, from its start to the kill, in whole seconds: both ends are chat lines. */
    Optional<Best> bestQuest(Tier tier) {
        return tracker.label("best_quest_" + suffix(tier)).flatMap(Best::parse);
    }

    Outcome recordQuest(Tier tier, long millis, long epochMillis) {
        var previous = bestQuest(tier);
        long ms = millis / 1000 * 1000;
        if (ms <= 0 || ms > LIMIT) return new Outcome(Kind.PARTIAL, previous, 0);
        long gap = previous.map(old -> ms - old.millis()).orElse(0L);
        if (previous.isPresent() && gap >= 0) return new Outcome(Kind.SLOWER, previous, gap);
        tracker.setLabel("best_quest_" + suffix(tier), ms + ";" + epochMillis);
        return new Outcome(previous.isEmpty() ? Kind.FIRST : Kind.RECORD, previous, gap);
    }

    /** Forgets the best times, and the fights the average is made from. */
    boolean forget(Tier tier) {
        if (best(tier).isEmpty() && bestQuest(tier).isEmpty() && fights(tier) == 0) return false;
        String key = suffix(tier);
        tracker.removeLabel(BEST + key);
        tracker.removeLabel("best_quest_" + key);
        tracker.replace("fights_" + key, 0);
        tracker.replace(TIMED + key, 0);
        tracker.replace(MILLIS + key, 0);
        return true;
    }

    /** Every tier with a record: {@code revenant 5}. */
    List<String> known() {
        var result = new ArrayList<String>();
        for (var line : SlayerLevels.values()) {
            for (int n = line.maxTier(); n > 0; n--) {
                var tier = new Tier(line, n);
                if (best(tier).isPresent() || bestQuest(tier).isPresent()) result.add(name(line) + " " + n);
            }
        }
        return result;
    }

    static String name(SlayerLevels line) {
        return line.shortName().toLowerCase(Locale.ROOT);
    }

    String summary() {
        var result = new StringJoiner(" · ");
        for (var line : SlayerLevels.values()) {
            for (int n = line.maxTier(); n > 0; n--) {
                Tier tier = new Tier(line, n);
                best(tier).ifPresent(b -> result.add(line.shortName()
                        + " " + tier.roman() + " " + time(b.millis())));
            }
        }
        return result.toString();
    }

    static String time(long millis) {
        return SkyblockCalendar.precise(millis);
    }
}
