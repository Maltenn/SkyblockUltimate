package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Set;

/**
 * Draws chosen mobs see-through, with their armor, what they hold and what they ride. Only the
 * picture changes: names, hitboxes and clicks stay as they are. Real players are never faded.
 * Nothing is faded where the renderer does not support it.
 */
@Experimental
public interface BodyFades {
    /** The game drops fainter pixels, so a body would vanish instead of fading. */
    int MIN = 15;
    int MAX = 100;

    /** Starts empty. Where several handles name one body, the newest wins. */
    Handle fade();

    /** Whether bodies can be drawn see-through this session. */
    default boolean available() { return false; }

    @Experimental
    interface Handle extends Subscription {
        /**
         * Replaces this handle's bodies.
         * @param ids entity ids, such as {@link io.github.maltenn.skyblockultimate.api.world.Mob#id()}
         * @param opacity percent, held between {@link #MIN} and {@link #MAX}
         */
        void set(Set<Integer> ids, int opacity);
    }
}
