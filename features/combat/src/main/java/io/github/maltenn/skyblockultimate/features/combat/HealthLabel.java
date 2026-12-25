package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;

final class HealthLabel {
    static final String FILLED = "■";
    static final String EMPTY = "□";

    private static final String[] BARS = new String[11];
    private static final String[] EXACT = new String[101];
    private static final String[] ESTIMATED = new String[101];
    static {
        for (int i = 0; i <= 100; i++) {
            EXACT[i] = i + "%";
            ESTIMATED[i] = "~" + i + "%";
        }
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
            default -> max.value() > 0 ? " " + Math.round(percent) + "%" : " " + number(health);
        };
    }

    /** The number beside a drawn bar. An estimated maximum is marked as in the text styles. */
    static String beside(long health, MaxHealthBook.Estimate max, String number) {
        return switch (number) {
            case "off" -> "";
            case "health" -> number(health) + "/" + maximum(max);
            default -> max.value() <= 0 ? number(health) : (max.exact() ? EXACT : ESTIMATED)[(int) Math.round(percent(health, max))];
        };
    }

    /** A bar in its text's tone. Without one it has the normal gradient: a bar is never white. */
    static Element meter(double progress, Tone tone) {
        return Ui.meter((float) progress, tone);
    }

    static Tone tone(double percent) {
        return percent >= 50 ? Tone.SUCCESS : percent >= 25 ? Tone.WARNING : Tone.DANGER;
    }

    static int color(double percent, String high, String mid, String low) {
        return percent >= 50 ? ColorCode.of(high, MobHealth.COLOR_HIGH)
                : percent >= 25 ? ColorCode.of(mid, MobHealth.COLOR_MID) : ColorCode.of(low, MobHealth.COLOR_LOW);
    }

    static String maximum(MaxHealthBook.Estimate max) {
        return max.value() <= 0 ? "?" : (max.exact() ? "" : "~") + number(max.value());
    }

    static String number(long value) {
        return ShortNumber.of(value);
    }
}
