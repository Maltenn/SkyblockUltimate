package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.Map;

/** Client-only colours for visible drops without a pre-existing glow. */
@Experimental
public interface DropOutlines {
    /** RGB by rarity. The newest open handle supplies the shared distance and count limits. */
    @Experimental
    record Rules(Map<Rarity, Integer> colors, int range, int maxItems) {
        public Rules {
            colors = Map.copyOf(colors);
            range = Math.clamp(range, 8, 48);
            maxItems = Math.clamp(maxItems, 1, 64);
        }

        /** Zero means vanilla. */
        public int outline(Rarity rarity) {
            Integer rgb = rarity == null ? null : colors.get(rarity);
            return rgb == null ? 0 : 0xFF000000 | rgb;
        }
    }

    /** Newest handle wins per rarity. */
    Handle show(Rules rules);

    default boolean available() { return false; }

    @Experimental
    interface Handle extends Subscription {
        /** Replace rules without changing priority. */
        void set(Rules rules);
    }
}
