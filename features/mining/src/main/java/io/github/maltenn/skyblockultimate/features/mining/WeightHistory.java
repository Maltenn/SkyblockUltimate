package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Closing scores are in hundredths. The tracker session spans island activations. */
final class WeightHistory {
    private final Tracker tracker;
    private final TreeMap<LocalDate, Long> closes = new TreeMap<>();
    private long savedAt = Long.MIN_VALUE;
    private LocalDate day;
    private long start;
    private boolean dirty;

    WeightHistory(Tracker tracker) {
        this.tracker = tracker;
        for (String line : tracker.label("history").orElse("").lines().toList()) {
            String[] fields = line.split("=");
            if (fields.length == 2) {
                try {
                    closes.put(LocalDate.parse(fields[0]), Long.parseLong(fields[1]));
                } catch (java.time.DateTimeException | NumberFormatException ignored) {
                    // Ignore a damaged close.
                }
            }
        }
    }

    record Gains(long session, long today, double hourly) {}

    /** Moves both baselines along, so that a corrected reading is no gain. */
    void correct(long delta) {
        if (delta == 0 || day == null) return;
        tracker.add("baseline", delta);
        start += delta;
        tracker.setLabel("day", day + "=" + start);
    }

    Gains update(LocalDate date, long now, long total, int days, long live) {
        if (tracker.session("baseline") == 0) tracker.add("baseline", total + 1);
        if (live > 0) tracker.add("live", live);
        if (!date.equals(day)) {
            day = date;
            String prefix = date + "=";
            start = tracker.label("day").filter(s -> s.startsWith(prefix))
                    .flatMap(s -> MiningTab.number(s.substring(prefix.length())).stream().boxed().findFirst())
                    .orElse(total);
            tracker.setLabel("day", prefix + start);
        }
        Long previous = closes.put(date, total);
        dirty |= previous == null || previous != total;
        while (closes.firstKey().isBefore(date.minusDays(days - 1))) {
            closes.pollFirstEntry();
            dirty = true;
        }
        if (savedAt == Long.MIN_VALUE || now - savedAt >= 60000) save(now);
        return new Gains(Math.max(0, total + 1 - (long) tracker.session("baseline")),
                Math.max(0, total - start), tracker.perHour("live") / 100);
    }

    void save(long now) {
        if (!dirty) return;
        tracker.setLabel("history", closes.entrySet().stream().map(Object::toString).collect(Collectors.joining("\n")));
        savedAt = now;
        dirty = false;
    }

    List<String> recent() {
        return closes.descendingMap().entrySet().stream().limit(7)
                .map(e -> e.getKey() + "  " + WeightCard.format(e.getValue())).toList();
    }
}
