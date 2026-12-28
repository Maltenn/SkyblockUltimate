package io.github.maltenn.skyblockultimate.core.hud;

import java.time.LocalDate;
import java.time.Month;

/** The holidays that dress the card edges ({@link SeasonEdge}), by the PC's own calendar. */
public enum Season {
    /** 18 October to 1 November. */
    HALLOWEEN,
    /** 1 December to 1 January. */
    CHRISTMAS,
    /** The week before Easter Sunday to Easter Monday. */
    EASTER;

    /** The holiday on this day, or null. The only place that knows the dates. */
    public static Season on(LocalDate day) {
        int year = day.getYear();
        if (within(day, LocalDate.of(year, Month.OCTOBER, 18), LocalDate.of(year, Month.NOVEMBER, 1))) {
            return HALLOWEEN;
        }
        if (day.getMonth() == Month.DECEMBER || day.getDayOfYear() == 1) {
            return CHRISTMAS;
        }
        LocalDate sunday = easterSunday(year);
        return within(day, sunday.minusDays(7), sunday.plusDays(1)) ? EASTER : null;
    }

    private static boolean within(LocalDate day, LocalDate first, LocalDate last) {
        return !day.isBefore(first) && !day.isAfter(last);
    }

    /** Easter Sunday of the Gregorian calendar (the anonymous computus). */
    static LocalDate easterSunday(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30;
        int l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int n = h + l - 7 * m + 114;
        return LocalDate.of(year, n / 31, n % 31 + 1);
    }
}
