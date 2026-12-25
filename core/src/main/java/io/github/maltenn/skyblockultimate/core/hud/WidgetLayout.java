package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Everything the user decided about one widget in one layout: where it sits, whether it is hidden,
 * whether it is locked against accidental moves, style changes, and when it shows.
 *
 * @param show {@code null} for the widget's own default ({@link
 *     io.github.maltenn.skyblockultimate.api.hud.HudWidget#show()})
 * @param atDefault the player never moved it: {@link #at} gives the place its feature picks now, whatever
 *     {@code placement} was when the entry was stored. Only the size in {@code placement} counts then
 */
public record WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style, Show show,
                           boolean atDefault) {
    public WidgetLayout {
        Objects.requireNonNull(placement);
        Objects.requireNonNull(style);
    }

    public WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style, Show show) {
        this(placement, hidden, locked, style, show, false);
    }

    public WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style) {
        this(placement, hidden, locked, style, null);
    }

    /** A card the player put there. */
    public static WidgetLayout of(Placement placement) {
        return new WidgetLayout(placement, false, false, WidgetStyle.NONE, null);
    }

    /** A card where its feature puts it. */
    public static WidgetLayout byDefault(Placement placement) {
        return new WidgetLayout(placement, false, false, WidgetStyle.NONE, null, true);
    }

    /** This entry with the place that counts: {@code start} (at its own size) if the player never moved the card. */
    public WidgetLayout at(Supplier<Placement> start) {
        return !atDefault ? this
                : new WidgetLayout(start.get().withScale(placement.scale()), hidden, locked, style, show, true);
    }

    /** Another size alone is no other place. */
    public WidgetLayout withPlacement(Placement value) {
        return new WidgetLayout(value, hidden, locked, style, show, atDefault && CardFlow.untouched(value, placement));
    }

    public WidgetLayout withHidden(boolean value) {
        return new WidgetLayout(placement, value, locked, style, show, atDefault);
    }

    public WidgetLayout withLocked(boolean value) {
        return new WidgetLayout(placement, hidden, value, style, show, atDefault);
    }

    public WidgetLayout withStyle(WidgetStyle value) {
        return new WidgetLayout(placement, hidden, locked, value, show, atDefault);
    }

    public WidgetLayout withShow(Show value) {
        return new WidgetLayout(placement, hidden, locked, style, value, atDefault);
    }
}
