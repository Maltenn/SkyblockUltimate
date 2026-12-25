package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** How reminder times are written. */
final class ReminderWords {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("H:mm", Locale.ROOT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d H:mm", Locale.ENGLISH);

    private ReminderWords() {}

    /** {@code 1d 2h}, {@code 1h 30m}, {@code 45s}: the two largest parts. */
    static String length(Duration length) {
        long seconds = Math.max(0, length.toSeconds());
        if (seconds < 60) return seconds + "s";
        if (seconds < 3600) return pair(seconds / 60, "m", seconds % 60, "s");
        if (seconds < 86400) return pair(seconds / 3600, "h", seconds % 3600 / 60, "m");
        return pair(seconds / 86400, "d", seconds % 86400 / 3600, "h");
    }

    private static String pair(long large, String unit, long small, String smaller) {
        return large + unit + (small == 0 ? "" : " " + small + smaller);
    }

    /** {@code 20:00}, {@code tomorrow 8:00}, {@code Jan 3 8:00}. */
    static String at(Instant due, Instant now, ZoneId zone) {
        var when = due.atZone(zone);
        long days = ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), when.toLocalDate());
        if (days == 0) return CLOCK.format(when);
        return days == 1 ? "tomorrow " + CLOCK.format(when) : DATE.format(when);
    }

    /** {@code in 1h 30m · 20:00}, or how long it has been due. */
    static String when(Instant due, Instant now, ZoneId zone) {
        if (due.isAfter(now)) return "in " + length(Duration.between(now, due)) + " · " + at(due, now, zone);
        return ago(due, now);
    }

    static String when(ReminderBook.Reminder reminder, Instant now, ZoneId zone) {
        return (reminder.isDue(now) ? ago(reminder.due(), now) : when(reminder.due(), now, zone)) + every(reminder);
    }

    private static String every(ReminderBook.Reminder reminder) {
        if (reminder.every() == 0) return "";
        return " · every " + (reminder.length() ? length(Duration.ofSeconds(reminder.every())) : "day");
    }

    static String ago(Instant due, Instant now) {
        var past = Duration.between(due, now);
        return past.toSeconds() < 60 ? "now" : length(past.truncatedTo(ChronoUnit.MINUTES)) + " ago";
    }
}
