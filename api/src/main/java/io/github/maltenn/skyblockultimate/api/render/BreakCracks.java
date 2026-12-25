package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Lets the cracks on the block the player is mining grow with the time it is expected to take, instead of in the
 * server's jumps. A picture only: when the block breaks and what is sent stay as they are.
 */
@Experimental
public interface BreakCracks {
    /** Asks for nothing until {@link Handle#set}. The newest open handle with a pace wins. */
    Handle show();

    /** Whether the drawing hook is there. */
    default boolean available() { return false; }

    /** An owned drawing request. */
    @Experimental
    interface Handle extends Subscription {
        void set(Pace pace);
    }

    /**
     * @param block the id of the kind of block this holds for
     * @param ticks how long one takes to break, 0 for the server's own cracks
     */
    @Experimental
    record Pace(String block, int ticks) {
        public static final Pace NONE = new Pace("", 0);
        private static final int LAST = 9;

        public Pace {
            if (ticks < 0) throw new IllegalArgumentException("ticks " + ticks);
        }

        /** The crack to draw, 0 to 9: never behind the server's, so a wrong guess cannot hide what it knows. */
        public int stage(long millis, int server) {
            if (ticks == 0 || millis < 0) return server;
            return Math.max(server, (int) Math.min(LAST, millis * (LAST + 1) / (ticks * 50L)));
        }
    }
}
