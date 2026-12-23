package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;

/** First-person render offset after confirmed local jumps. Client thread only. */
@Experimental
public interface CameraGlides {
    /** Newest request wins. Duration is clamped to 40..200 ms. */
    Handle request(int millis);

    boolean available();

    @Experimental
    interface Handle extends Subscription {
        /** Renew priority and discard pending motion. */
        void set(int millis);

        /** Offer one local attempt. Zero range withdraws an earlier attempt. */
        void used(ItemUsed use, int range);

        @Override
        void close();
    }
}
