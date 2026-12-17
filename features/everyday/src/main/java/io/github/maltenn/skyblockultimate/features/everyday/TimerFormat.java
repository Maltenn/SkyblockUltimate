package io.github.maltenn.skyblockultimate.features.everyday;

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
        if (seconds < 60) return Math.max(0, seconds) + "s";
        if (seconds % 3600 == 0) return seconds / 3600 + "h";
        return seconds / 60 + "m" + (seconds % 60 == 0 ? "" : " " + seconds % 60 + "s");
    }
}
