package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Today, this week and this month from totals that only ever add up: each period keeps what the totals
 * were when it began, as one label on the tracker, so they need no history and survive restarts.
 */
final class ProfitPeriods {
    enum Period {
        SESSION("Session"), TODAY("Today"), WEEK("This week"), MONTH("This month"), ALL("All time");

        final String title;

        Period(String title) {
            this.title = title;
        }

        static Period of(String id) {
            return valueOf(id.toUpperCase(Locale.ROOT));
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        private LocalDate start(LocalDate today) {
            return switch (this) {
                case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                case MONTH -> today.withDayOfMonth(1);
                default -> today;
            };
        }
    }

    static final List<Period> DATED = List.of(Period.TODAY, Period.WEEK, Period.MONTH);
    /** Seconds of activity, kept beside the item counts. Lower case, so no item can have this key. */
    static final String ACTIVE = "active";

    private final Tracker tracker;
    private final Map<Period, Map<String, Double>> starts = new EnumMap<>(Period.class);
    private LocalDate read;

    ProfitPeriods(Tracker tracker) {
        this.tracker = tracker;
    }

    /** Reads the labels again, after the tracker went to another profile. */
    void reread() {
        read = null;
    }

    boolean knows(LocalDate today) {
        return today.equals(read);
    }

    /** Call before anything is counted. True when a period began. */
    boolean roll(LocalDate today, Collection<String> keys) {
        if (knows(today)) return false;
        read = today;
        for (Period period : DATED) {
            String stamp = period.start(today).toString();
            String saved = tracker.label(period.id()).orElse("");
            if (saved.equals(stamp) || saved.startsWith(stamp + " ")) {
                starts.put(period, parse(saved.substring(stamp.length())));
                continue;
            }
            var totals = new TreeMap<String, Double>();
            for (String key : keys) {
                double total = tracker.total(key);
                if (total != 0) totals.put(key, total);
            }
            starts.put(period, totals);
            write(period, stamp);
        }
        return true;
    }

    /** An item is gone for good, so its count starts at nothing again. */
    void forget() {
        for (Period period : DATED) tracker.removeLabel(period.id());
        starts.clear();
        read = null;
    }

    double amount(Period period, String key) {
        if (period == Period.SESSION) return tracker.session(key);
        double total = tracker.total(key);
        if (period == Period.ALL) return total;
        double start = starts.getOrDefault(period, Map.of()).getOrDefault(key, 0.0);
        // Moving yesterday's items away today leaves nothing for today, not less than nothing.
        return Math.max(0, total - start);
    }

    private void write(Period period, String stamp) {
        var text = new StringBuilder(stamp);
        starts.get(period).forEach((key, total) -> text.append(' ').append(key).append('=')
                .append(total == Math.rint(total) && Math.abs(total) < 1e15 ? Long.toString(total.longValue()) : total.toString()));
        tracker.setLabel(period.id(), text.toString());
    }

    private static Map<String, Double> parse(String text) {
        var totals = new TreeMap<String, Double>();
        for (String part : text.strip().split(" ")) {
            int equals = part.lastIndexOf('=');
            if (equals > 0) SavedNumbers.decimal(part.substring(equals + 1)).ifPresent(n -> totals.put(part.substring(0, equals), n));
        }
        return totals;
    }
}
