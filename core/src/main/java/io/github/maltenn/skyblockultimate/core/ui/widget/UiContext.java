package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import java.util.Objects;

/** What every component needs from its surroundings: measuring, the theme, time and the clipboard. */
public record UiContext(TextMeasurer measurer, Theme theme, AnimationClock clock, Clipboard clipboard) {
    public UiContext {
        Objects.requireNonNull(measurer);
        Objects.requireNonNull(theme);
        Objects.requireNonNull(clock);
        Objects.requireNonNull(clipboard);
    }

    public float spacing() {
        return theme.number("spacing", 4);
    }

    public float radius() {
        return theme.number("radius", 0);
    }

    public double durationMs() {
        return clock.reducedMotion() ? 0 : theme.number("duration", 150);
    }
}
