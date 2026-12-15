package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import java.util.Objects;

/**
 * Everything the user decided about one widget in one layout: where it sits, whether it is hidden,
 * whether it is locked against accidental moves, style changes, and when it shows.
 *
 * @param show {@code null} for the widget's own default ({@link
 *     io.github.maltenn.skyblockultimate.api.hud.HudWidget#show()})
 */
public record WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style, Show show) {
    public WidgetLayout {
        Objects.requireNonNull(placement);
        Objects.requireNonNull(style);
    }

    public WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style) {
        this(placement, hidden, locked, style, null);
    }

    public static WidgetLayout of(Placement placement) {
        return new WidgetLayout(placement, false, false, WidgetStyle.NONE, null);
    }

    public WidgetLayout withPlacement(Placement value) {
        return new WidgetLayout(value, hidden, locked, style, show);
    }

    public WidgetLayout withHidden(boolean value) {
        return new WidgetLayout(placement, value, locked, style, show);
    }

    public WidgetLayout withLocked(boolean value) {
        return new WidgetLayout(placement, hidden, value, style, show);
    }

    public WidgetLayout withStyle(WidgetStyle value) {
        return new WidgetLayout(placement, hidden, locked, value, show);
    }

    public WidgetLayout withShow(Show value) {
        return new WidgetLayout(placement, hidden, locked, style, value);
    }
}
