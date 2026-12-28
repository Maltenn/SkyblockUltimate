package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;

final class TimerFormat {
    private TimerFormat() {}

    static String clock(long millis, boolean tenths) {
        millis = Math.max(0, millis);
        long seconds = millis / 1000;
        long minutes = seconds / 60;
        String tail = ":" + two(seconds % 60);
        if (minutes >= 60) return minutes / 60 + ":" + two(minutes % 60) + tail;
        return minutes + tail + (tenths ? "." + millis / 100 % 10 : "");
    }

    private static String two(long n) { return n < 10 ? "0" + n : Long.toString(n); }

    static String compact(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }
}
