package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Tone;

final class HealthLabel {
    static final String FILLED = "■";
    static final String EMPTY = "□";

    private static final String[] BARS = new String[11];
    static {
        for (int i = 0; i <= 10; i++) BARS[i] = FILLED.repeat(i) + EMPTY.repeat(10 - i);
    }

    private HealthLabel() {}

    static double percent(long health, MaxHealthBook.Estimate max) {
        return max.value() <= 0 ? 0 : Math.clamp(100.0 * health / max.value(), 0, 100);
    }

    static String text(long health, MaxHealthBook.Estimate max, String style) {
        double percent = percent(health, max);
        int count = (int) Math.round(percent / 10);
        String bar = BARS[count];
        if ("bar".equals(style)) return bar;
        return bar + switch (style) {
            case "numbers" -> " " + number(health) + "/" + maximum(max);
            default -> max.value() > 0 ? " " + Math.round(percent) + "%" : " ?";
        };
    }

    /** The number beside a drawn bar. An estimated maximum is marked as in the text styles. */
    static String beside(long health, MaxHealthBook.Estimate max, String number) {
        return switch (number) {
            case "off" -> "";
            case "health" -> number(health) + "/" + maximum(max);
            default -> max.value() <= 0 ? "?" : (max.exact() ? "" : "~") + Math.round(percent(health, max)) + "%";
        };
    }

    static Tone tone(double percent) {
        return percent >= 50 ? Tone.SUCCESS : percent >= 25 ? Tone.WARNING : Tone.DANGER;
    }

    static int color(double percent, String high, String mid, String low) {
        return BossHighlight.color(percent >= 50 ? high : percent >= 25 ? mid : low);
    }

    static String maximum(MaxHealthBook.Estimate max) {
        return max.value() <= 0 ? "?" : (max.exact() ? "" : "~") + number(max.value());
    }

    static String number(long value) {
        if (value < 1000) {
            return Long.toString(value);
        }
        long unit = value >= 999_950_000 ? 1_000_000_000 : value >= 999_950 ? 1_000_000 : 1000;
        String suffix = unit == 1000 ? "k" : unit == 1_000_000 ? "M" : "B";
        long tenths = Math.round(value * 10.0 / unit);
        return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + suffix;
    }
}
