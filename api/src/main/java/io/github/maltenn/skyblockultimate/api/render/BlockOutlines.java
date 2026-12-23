package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/** Changes only the appearance of vanilla's selected block. Newest open handle wins. */
@Experimental
public interface BlockOutlines {
    ValueKey<Boolean> AVAILABLE = ValueKey.of("world.block_outline_available", Boolean.class);

    /** RGB colours, independent opacity percentages and line width in pixels. */
    @Experimental
    record Look(int outline, int fill, int strength, int fillStrength, double width, boolean smooth) {}

    static Look normalize(Look look) {
        return new Look(look.outline & 0xffffff, look.fill & 0xffffff,
                Math.clamp(look.strength, 0, 100), Math.clamp(look.fillStrength, 0, 100),
                Double.isNaN(look.width) ? 3 : Math.clamp(look.width, .5, 8), look.smooth);
    }

    Handle show(Look look);
    boolean available();

    @Experimental
    interface Handle extends Subscription {
        void set(Look look);
    }
}
