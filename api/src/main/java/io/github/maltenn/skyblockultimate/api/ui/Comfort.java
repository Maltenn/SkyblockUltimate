package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

/**
 * What the player needs rather than likes (docs/accessibility.md), for a feature that has to do something about it
 * itself. Most need nothing: a {@link Tone}, a slot tint and
 * {@link io.github.maltenn.skyblockultimate.api.world.WorldShapes.Handle#meaning} follow the safe colours on their own.
 */
@Experimental
public final class Comfort {
    /** True while the player wants colour-blind safe colours: show in a mark or a word what a colour says alone. */
    public static final ValueKey<Boolean> SAFE_COLORS = ValueKey.of("comfort.safe_colors", Boolean.class);
    /** True while nothing may flash: Reduce motion, or the game's own Hide Lightning Flashes. */
    public static final ValueKey<Boolean> NO_FLASHES = ValueKey.of("comfort.no_flashes", Boolean.class);

    private Comfort() {
    }

    public static boolean safeColors(ValueReader values) {
        return values.get(SAFE_COLORS).orElse(false);
    }

    public static boolean noFlashes(ValueReader values) {
        return values.get(NO_FLASHES).orElse(false);
    }
}
