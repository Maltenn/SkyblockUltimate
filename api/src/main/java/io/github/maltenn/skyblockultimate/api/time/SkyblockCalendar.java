package io.github.maltenn.skyblockultimate.api.time;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * The SkyBlock clock, computed from real time (docs/game/islands-events-mayors.md section 1).
 *
 * <p>One SkyBlock year is 124 real hours, a day is 20 real minutes and an hour 50 real seconds.
 * Year 1, Early Spring 1st, 00:00 began at Unix second {@value #EPOCH_SECOND}. Pure arithmetic: no
 * game connection is needed, so features can show dates and event countdowns anywhere.
 */
@Experimental
public final class SkyblockCalendar {
    /** Year 1, Early Spring 1st, 00:00 on the main server (2019-06-11 17:55:00 UTC). */
    public static final long EPOCH_SECOND = 1_560_275_700L;
    public static final long HOUR_SECONDS = 50;
    public static final long DAY_SECONDS = 1_200;
    public static final int DAYS_PER_MONTH = 31;
    public static final int DAYS_PER_YEAR = 372;
    public static final long YEAR_SECONDS = DAY_SECONDS * DAYS_PER_YEAR;

    private SkyblockCalendar() {
    }

    /** A moment on the SkyBlock clock. */
    @Experimental
    public record Time(int year, SkyblockDate date, int hour, int minute) {
        public Time {
            Objects.requireNonNull(date, "date");
        }

        /** Like the sidebar: {@code 8:50am}, with the minute rounded down to tens as Hypixel does. */
        public String clock() {
            int shown = hour % 12 == 0 ? 12 : hour % 12;
            return shown + ":" + (minute / 10) + "0" + (hour < 12 ? "am" : "pm");
        }

        /** {@code Late Winter 14th, Year 531}. */
        public String dateText() {
            return date.season().displayName() + " " + ordinal(date.day()) + ", Year " + year;
        }
    }

    /** The SkyBlock time at a real moment. Moments before the epoch are clamped to it. */
    public static Time at(Instant moment) {
        long s = Math.max(0, moment.getEpochSecond() - EPOCH_SECOND);
        int year = (int) (s / YEAR_SECONDS) + 1;
        int dayOfYear0 = (int) ((s % YEAR_SECONDS) / DAY_SECONDS);
        long inDay = s % DAY_SECONDS;
        int hour = (int) (inDay / HOUR_SECONDS);
        int minute = (int) ((inDay % HOUR_SECONDS) * 60 / HOUR_SECONDS);
        SkyblockDate.Season season = SkyblockDate.Season.values()[dayOfYear0 / DAYS_PER_MONTH];
        return new Time(year, new SkyblockDate(season, dayOfYear0 % DAYS_PER_MONTH + 1), hour, minute);
    }

    /** The real moment a SkyBlock day begins (00:00). */
    public static Instant startOf(int year, SkyblockDate date) {
        if (year < 1) {
            throw new IllegalArgumentException("year must be at least 1: " + year);
        }
        long day = (long) (year - 1) * DAYS_PER_YEAR + date.dayOfYear() - 1;
        return Instant.ofEpochSecond(EPOCH_SECOND + day * DAY_SECONDS);
    }

    /** Index of the SkyBlock day containing {@code moment}, counted from day 0 at the epoch. */
    public static long dayIndex(Instant moment) {
        return Math.floorDiv(moment.getEpochSecond() - EPOCH_SECOND, DAY_SECONDS);
    }

    /** The real moment SkyBlock day {@code index} begins. */
    public static Instant startOfDay(long index) {
        return Instant.ofEpochSecond(EPOCH_SECOND + index * DAY_SECONDS);
    }

    /** {@code 1st}, {@code 2nd}, {@code 3rd}, {@code 11th}, {@code 22nd}. */
    public static String ordinal(int day) {
        int mod100 = day % 100;
        String suffix;
        if (mod100 >= 11 && mod100 <= 13) {
            suffix = "th";
        } else {
            suffix = switch (day % 10) {
                case 1 -> "st";
                case 2 -> "nd";
                case 3 -> "rd";
                default -> "th";
            };
        }
        return day + suffix;
    }

    /** {@link #countdown(long)} for a duration. */
    public static String countdown(Duration left) {
        return countdown(left.getSeconds());
    }

    /**
     * A length of time as every card, alert and tooltip writes it: {@code 45s}, {@code 12m 40s},
     * {@code 3h 5m}, {@code 2d 4h}, and without a zero part {@code 12m}, {@code 3h}, {@code 2d}.
     * Negative lengths read as {@code 0s}.
     */
    public static String countdown(long seconds) {
        long s = Math.max(0, seconds);
        if (s < 60) {
            return s + "s";
        }
        if (s < 3_600) {
            return pair(s / 60, "m", s % 60, "s");
        }
        if (s < 86_400) {
            return pair(s / 3_600, "h", s % 3_600 / 60, "m");
        }
        return pair(s / 86_400, "d", s % 86_400 / 3_600, "h");
    }

    /** Only the larger part, {@code 45s}, {@code 12m}, {@code 3h} or {@code 2d}: for an age or a rough guess. */
    public static String rough(long seconds) {
        long s = Math.max(0, seconds);
        return s < 60 ? s + "s" : s < 3_600 ? s / 60 + "m" : s < 86_400 ? s / 3_600 + "h" : s / 86_400 + "d";
    }

    /** A measured time to a tenth of a second: {@code 48.2s}, {@code 1m 12.4s}. */
    public static String precise(long millis) {
        long tenths = Math.max(0, Math.round(millis / 100.0));
        String rest = tenths % 600 / 10 + "." + tenths % 10 + "s";
        return tenths < 600 ? rest : tenths / 600 + "m " + rest;
    }

    private static String pair(long large, String unit, long small, String smaller) {
        return small == 0 ? large + unit : large + unit + " " + small + smaller;
    }
}
