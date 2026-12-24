package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Keeps ground the server has already sent in view after the server takes it back. Remembered ground
 * is only drawn: block reads, sight checks and every other service still see it as not loaded.
 * Client thread only.
 */
@Experimental
public interface FarTerrain {
    /** Newest request wins. */
    Handle request(Request request);

    /** What the platform is doing right now. */
    Status status();

    /** Throws away everything remembered, on every island, also on disk. */
    void forget();

    /**
     * @param distance how far to draw, in chunks, 4 to 32
     * @param store whether islands with one fixed map are remembered after leaving them
     */
    @Experimental
    record Request(int distance, boolean store) {
        public Request {
            distance = Math.clamp(distance, 4, 32);
        }
    }

    /** Why remembered ground is or is not drawn. */
    @Experimental
    enum State {
        /** Nobody asked for it. */
        OFF,
        /** Drawing, or ready to. */
        ON,
        /** This place is never remembered, or it is not known yet where the player is. */
        NOT_HERE,
        /** Another mod already does this. */
        OTHER_MOD,
        /** The game or Sodium changed in a way this does not support. */
        UNAVAILABLE
    }

    /**
     * @param state why ground is or is not drawn
     * @param known chunks remembered for this island
     * @param shown remembered chunks in view
     */
    @Experimental
    record Status(State state, int known, int shown) {
        public static final Status OFF = new Status(State.OFF, 0, 0);
    }

    @Experimental
    interface Handle extends Subscription {
        void set(Request request);

        @Override
        void close();
    }
}
