package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.Placement;
import java.util.Objects;

/**
 * Everything the user decided about one widget in one layout: where it sits, whether it is hidden,
 * whether it is locked against accidental moves, and style changes.
 */
public record WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style) {
    public WidgetLayout {
        Objects.requireNonNull(placement);
        Objects.requireNonNull(style);
    }

    public static WidgetLayout of(Placement placement) {
        return new WidgetLayout(placement, false, false, WidgetStyle.NONE);
    }

    public WidgetLayout withPlacement(Placement value) {
        return new WidgetLayout(value, hidden, locked, style);
    }

    public WidgetLayout withHidden(boolean value) {
        return new WidgetLayout(placement, value, locked, style);
    }

    public WidgetLayout withLocked(boolean value) {
        return new WidgetLayout(placement, hidden, value, style);
    }

    public WidgetLayout withStyle(WidgetStyle value) {
        return new WidgetLayout(placement, hidden, locked, value);
    }
}
