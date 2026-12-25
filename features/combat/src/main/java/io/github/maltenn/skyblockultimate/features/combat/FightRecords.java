package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.combat.FightClock.Fight;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.StringJoiner;

record FightRecords(Tracker tracker) {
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
        return tracker.label("best_" + suffix(tier)).flatMap(Best::parse);
    }

    long fights(Tier tier) {
        return (long) tracker.total("fights_" + suffix(tier));
    }

    double average(Tier tier) {
        long count = fights(tier);
        return count == 0 ? 0 : tracker.total("fight_ms_" + suffix(tier)) / count;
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
        tracker.add("fight_ms_" + key, ms);
        long gap = previous.map(old -> ms - old.millis()).orElse(0L);
        if (previous.isPresent() && gap >= 0) return new Outcome(Kind.SLOWER, previous, gap);
        tracker.setLabel("best_" + key, ms + ";" + epochMillis);
        return new Outcome(previous.isEmpty() ? Kind.FIRST : Kind.RECORD, previous, gap);
    }

    /** Forgets the best time, and the fights the average is made from. */
    boolean forget(Tier tier) {
        if (best(tier).isEmpty() && fights(tier) == 0) return false;
        String key = suffix(tier);
        tracker.removeLabel("best_" + key);
        tracker.replace("fights_" + key, 0);
        tracker.replace("fight_ms_" + key, 0);
        return true;
    }

    /** Every tier with a record: {@code revenant 5}. */
    List<String> known() {
        var result = new ArrayList<String>();
        for (var line : SlayerLevels.values()) {
            for (int n = line.maxTier(); n > 0; n--) {
                if (best(new Tier(line, n)).isPresent()) result.add(name(line) + " " + n);
            }
        }
        return result;
    }

    static String name(SlayerLevels line) {
        return line.boss.substring(0, line.boss.indexOf(' ')).toLowerCase(Locale.ROOT);
    }

    String summary() {
        var result = new StringJoiner(" · ");
        for (var line : SlayerLevels.values()) {
            for (int n = line.maxTier(); n > 0; n--) {
                Tier tier = new Tier(line, n);
                best(tier).ifPresent(b -> result.add(line.boss.substring(0, line.boss.indexOf(' '))
                        + " " + tier.roman() + " " + time(b.millis())));
            }
        }
        return result.toString();
    }

    static String time(long millis) {
        long tenths = Math.round(millis / 100.0);
        if (tenths < 600) return tenths / 10 + "." + tenths % 10 + "s";
        return String.format(Locale.ROOT, "%d:%02d.%d", tenths / 600, tenths / 10 % 60, tenths % 10);
    }
}
