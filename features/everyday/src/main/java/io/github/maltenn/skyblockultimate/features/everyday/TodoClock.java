package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

final class TodoClock {
    private TodoClock() {}

    // Resolve the boundary on each calendar date, including skipped and repeated hours.
    private static Instant boundary(LocalDate date, TodoTask task, ZoneId zone) {
        return date.atTime(task.hour(), 0).atZone(zone).toInstant();
    }

    private static LocalDate day(TodoTask task, Instant now, ZoneId zone) {
        var date = LocalDate.ofInstant(now, zone);
        if (now.isBefore(boundary(date, task, zone))) date = date.minusDays(1);
        while (task.weekly() && !task.on(date.getDayOfWeek())) date = date.minusDays(1);
        return date;
    }

    private static LocalDate next(TodoTask task, LocalDate day) {
        do day = day.plusDays(1); while (task.weekly() && !task.on(day.getDayOfWeek()));
        return day;
    }

    static String period(TodoTask task, Instant now, ZoneId zone) {
        return switch (task.reset()) {
            case "once" -> "once";
            case "daily" -> day(task, now, zone).toString();
            default -> task.weekly() ? day(task, now, zone).toString() : "";
        };
    }

    static Optional<Instant> nextReset(TodoTask task, Instant now, ZoneId zone, Optional<Instant> finishedAt) {
        return switch (task.reset()) {
            case "hours", "minutes" -> finishedAt.map(at -> at.plusSeconds(task.pause()));
            case "once" -> Optional.empty();
            default -> Optional.of(boundary(next(task, day(task, now, zone)), task, zone));
        };
    }

    record TodoState(String period, int progress, long finishedAtMillis) {
        static final TodoState EMPTY = new TodoState("", 0, 0);

        String encode() { return period + "|" + progress + "|" + finishedAtMillis; }

        static TodoState decode(String text) {
            if (text == null) return EMPTY;
            String[] parts = text.split("\\|", -1);
            if (parts.length != 3) return EMPTY;
            try {
                if (!parts[0].isEmpty() && !parts[0].equals("once")) LocalDate.parse(parts[0]);
                int n = Integer.parseInt(parts[1]);
                long at = Long.parseLong(parts[2]);
                if (n < 0 || n > 100 || at < 0 || n == 0 && at != 0) return EMPTY;
                return new TodoState(parts[0], n, at);
            } catch (DateTimeException | NumberFormatException e) {
                return EMPTY;
            }
        }
    }

    static TodoState current(TodoTask task, TodoState saved, Instant now, ZoneId zone) {
        String period = period(task, now, zone);
        if (!period.equals(saved.period())) return new TodoState(period, 0, 0);
        if (saved.progress() < task.count()) return new TodoState(period, saved.progress(), 0);
        long finish = saved.finishedAtMillis();
        if (task.timed() && !now.isBefore(Instant.ofEpochMilli(finish).plusSeconds(task.pause())))
            return TodoState.EMPTY;
        return new TodoState(period, task.count(), finish);
    }
}
