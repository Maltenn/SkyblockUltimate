package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;

/** A small notice as {@link AlertCenter} shows it, in both of its designs, for the setup tour. */
public final class NoticeSample {
    /** The widget the notices stand in. */
    public static final Id WIDGET = Id.of("sbu.alert.toast");
    /** How long the sample stays before it leaves, in ms. */
    public static final double LENGTH_MS = 3600;
    private static final String TITLE = "Inventory full";
    private static final String TEXT = "Your sacks still have room";

    private NoticeSample() {
    }

    private static ToastStack.Card card(double age) {
        int left = (int) Math.ceil(ToastStack.STEPS * (1 - Math.clamp(age / LENGTH_MS, 0, 1)));
        return new ToastStack.Card("minecraft:chest", TITLE, TEXT, 1, left);
    }

    /** What stands in chat instead while the notices are off. */
    public static String chat() {
        return TITLE + ": " + TEXT;
    }

    /** The card design, before the player's card style is on it. */
    public static Element.Box card() {
        return (Element.Box) AlertCenter.notice(card(LENGTH_MS / 3));
    }

    /** The unrolling design {@code age} ms after it came, its right edge at {@code right}. */
    public static void unroll(Painter out, TextMeasurer measurer, Theme theme, double age, boolean still, float right, float y,
            MotionStyle style) {
        unroll(out, measurer, theme, age, LENGTH_MS, still, right, y, style);
    }

    /** As above for one that stays {@code length} ms. */
    public static void unroll(Painter out, TextMeasurer measurer, Theme theme, double age, double length, boolean still,
            float right, float y, MotionStyle style) {
        NewsRoll.sample(out, card(still ? LENGTH_MS / 3 : age / length * LENGTH_MS), measurer, theme, age, length, still, right, y, style);
    }
}
