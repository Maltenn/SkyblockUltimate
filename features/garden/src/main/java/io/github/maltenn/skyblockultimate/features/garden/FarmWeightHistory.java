package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

final class FarmWeightHistory {
    record Gains(double session, double today, double hourly) {}
    private final Tracker tracker;
    private final NavigableMap<LocalDate, Long> closes = new TreeMap<>();
    private LocalDate date;
    private BigDecimal start;
    private BigDecimal sessionStart;
    private long saved = -60000;
    /** The lines of {@link #recent}, null after a change. */
    private List<String> recent;

    FarmWeightHistory(Tracker tracker) {
        this.tracker = tracker;
        tracker.label("history").ifPresent(text -> text.lines().forEach(line -> {
            int split = line.indexOf('=');
            if (split <= 0) return;
            try {
                closes.put(LocalDate.parse(line.substring(0, split)), Long.parseLong(line.substring(split + 1)));
            } catch (DateTimeException | NumberFormatException ignored) {
                // A damaged day does not invalidate the other daily closes.
            }
        }));
    }

    /** Moves both baselines along, so that a corrected reading is no gain. */
    void correct(BigDecimal delta) {
        if (delta.signum() == 0 || date == null) return;
        sessionStart = sessionStart.add(delta);
        tracker.setLabel("session_start", sessionStart.toPlainString());
        start = start.add(delta);
        tracker.setLabel("day", date + "=" + start.toPlainString());
    }

    Gains update(LocalDate day, long now, BigDecimal total, int days, double live) {
        // The tracker session survives island restarts. Keep the unrounded decimal alongside it.
        if (tracker.session("baseline") == 0) {
            tracker.add("baseline", 1);
            tracker.setLabel("session_start", total.toPlainString());
            sessionStart = total;
        } else if (sessionStart == null) {
            sessionStart = total;
            try {
                sessionStart = tracker.label("session_start").map(BigDecimal::new).orElse(total);
            } catch (NumberFormatException ignored) {
                // Replace an unreadable baseline.
                tracker.setLabel("session_start", total.toPlainString());
            }
        }
        if (live > 0) tracker.add("live", live);
        if (!day.equals(date)) {
            date = day;
            String prefix = day + "=";
            start = total;
            try {
                start = tracker.label("day").filter(s -> s.startsWith(prefix))
                        .map(s -> new BigDecimal(s.substring(prefix.length()))).orElse(total);
            } catch (NumberFormatException ignored) {
                // Replace an unreadable baseline.
            }
            tracker.setLabel("day", prefix + start);
        }
        long close = FarmWeightMath.round(total).movePointRight(2).longValue();
        Long before = closes.put(day, close);
        if (before == null || before != close || closes.size() > days) recent = null;
        while (closes.size() > days) closes.pollFirstEntry();
        if (now - saved >= 60000) {
            save();
            saved = now;
        }
        return new Gains(total.subtract(sessionStart).doubleValue(),
                total.subtract(start).doubleValue(), tracker.perHour("live"));
    }

    void save() {
        if (!closes.isEmpty()) tracker.setLabel("history",
                closes.entrySet().stream().map(Object::toString).collect(Collectors.joining("\n")));
    }

    List<String> recent() {
        if (recent == null) recent = closes.descendingMap().entrySet().stream().limit(7)
                .map(e -> e.getKey() + "  " + FarmWeightCard.format(BigDecimal.valueOf(e.getValue(), 2))).toList();
        return recent;
    }
}
