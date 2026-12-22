package io.github.maltenn.skyblockultimate.features.dungeons;

/** Fixed-width fractions for the live split cards. Round the magnitude before restoring the sign. */
final class SplitTime {
    private SplitTime() {}

    static String clock(long seconds) {
        long part = seconds % 60;
        return seconds / 60 + ":" + (part >= 0 && part < 10 ? "0" : "") + part;
    }

    static String seconds(long millis, boolean precise) {
        long rounded = precise ? (millis + 5) / 10 : (millis + 50) / 100;
        if (!precise) return rounded / 10 + "." + rounded % 10;
        long fraction = rounded % 100;
        return rounded / 100 + (fraction < 10 ? ".0" : ".") + fraction;
    }

    static String signed(long millis, boolean precise, String minus) {
        return (millis < 0 ? minus : "+") + seconds(Math.abs(millis), precise);
    }
}
