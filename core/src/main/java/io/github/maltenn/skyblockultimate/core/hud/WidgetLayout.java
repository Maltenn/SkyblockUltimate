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
 * @param sized the player gave this card a size of its own; every other card has the size of all cards
 *     ({@link HudLayout#cardScale()})
 */
public record WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style, Show show,
                           boolean atDefault, boolean sized) {
    public WidgetLayout {
        Objects.requireNonNull(placement);
        Objects.requireNonNull(style);
    }

    /** An entry whose size says itself whether the player chose it: any but 100 % (layouts from before one size for all). */
    public WidgetLayout(Placement placement, boolean hidden, boolean locked, WidgetStyle style, Show show, boolean atDefault) {
        this(placement, hidden, locked, style, show, atDefault, placement.scale() != 1);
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
                : new WidgetLayout(start.get().withScale(placement.scale()), hidden, locked, style, show, true, sized);
    }

    /** Another size alone is no other place. */
    public WidgetLayout withPlacement(Placement value) {
        return new WidgetLayout(value, hidden, locked, style, show, atDefault && CardFlow.untouched(value, placement),
                sized || value.scale() != placement.scale());
    }

    /** The player's own size for this card, also when it is the one it had. */
    public WidgetLayout withSize(float scale) {
        return new WidgetLayout(placement.withScale(scale), hidden, locked, style, show, atDefault, true);
    }

    /** This card where {@code other} is, and as large. */
    WidgetLayout placedLike(WidgetLayout other) {
        return new WidgetLayout(other.placement, hidden, locked, style, show, atDefault, other.sized);
    }

    /** At the size of all cards, unless it has its own. */
    WidgetLayout sharing(float scale) {
        return sized || placement.scale() == scale ? this
                : new WidgetLayout(placement.withScale(scale), hidden, locked, style, show, atDefault, false);
    }

    public WidgetLayout withHidden(boolean value) {
        return new WidgetLayout(placement, value, locked, style, show, atDefault, sized);
    }

    public WidgetLayout withLocked(boolean value) {
        return new WidgetLayout(placement, hidden, value, style, show, atDefault, sized);
    }

    public WidgetLayout withStyle(WidgetStyle value) {
        return new WidgetLayout(placement, hidden, locked, value, show, atDefault, sized);
    }

    public WidgetLayout withShow(Show value) {
        return new WidgetLayout(placement, hidden, locked, style, value, atDefault, sized);
    }
}
