package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;

record ObtainedDate(LocalDate date, LocalDate today) {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_FIRST = strict("M/d/uu h:m a");
    private static final DateTimeFormatter DAY_FIRST = strict("d/M/uu H:m");

    private static DateTimeFormatter strict(String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }

    static Optional<ObtainedDate> read(SkyblockItem item, LocalDate today, ZoneId zone) {
        Object value = item.attributes().get("timestamp");
        LocalDate date;
        if (value instanceof String text) {
            try {
                text = text.strip().toUpperCase(Locale.ENGLISH);
                var format = text.endsWith("M") ? MONTH_FIRST : DAY_FIRST;
                date = LocalDateTime.parse(text, format).toLocalDate();
            } catch (DateTimeException invalid) {
                return Optional.empty();
            }
        } else {
            long millis = ItemDetails.whole(item, "timestamp");
            if (millis < 0) return Optional.empty();
            date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate();
        }
        if (date.getYear() < 2019 || date.isAfter(today.plusDays(1))) return Optional.empty();
        return Optional.of(new ObtainedDate(date, today));
    }

    long days() {
        return Math.max(0, ChronoUnit.DAYS.between(date, today));
    }

    String text() {
        return "Obtained " + DISPLAY.format(date) + " · " + age();
    }

    private String age() {
        if (days() == 0) return "today";
        Period age = Period.between(date, today);
        if (age.getYears() > 0) {
            return age.getYears() + "y" + (age.getMonths() > 0 ? " " + age.getMonths() + "m" : "") + " old";
        }
        String months = age.getMonths() == 0 ? "" : age.getMonths() + "m";
        String days = age.getDays() == 0 ? "" : age.getDays() + "d";
        return (months + " " + days).strip() + " old";
    }
}
