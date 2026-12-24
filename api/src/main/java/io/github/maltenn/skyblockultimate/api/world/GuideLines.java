package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Which guide draws its line along the ground: one at a time. A guide keeps the line until it ends, until it has had no
 * way for two seconds, or until a guide of a higher {@link Rank} has a way. Marks, cards and values are not part of
 * this: they stay while a guide waits. Client thread only.
 */
@Experimental
public interface GuideLines {
    /** Who goes first, the highest first. Guides of the same rank never take the line from each other. */
    @Experimental
    enum Rank {
        /** Out of a place that kills soon. No other line knows the way out. */
        ESCAPE,
        /** Around known dangers. A line that does not know them would lead into them. */
        GUARDED,
        /** The player typed or clicked this very destination. */
        ASKED,
        /** A search the player just began that is over in minutes. */
        SEARCH,
        /** A task with a time limit, or a reward that is ready. */
        TIMED,
        /** What the player began by doing it and what ends by itself when they stop, such as a hunt for collectibles. */
        STARTED,
        /** What the player switched on in the settings, so it is there on every visit. */
        CHOSEN,
        /** A task of the game that waits as long as it has to. */
        TASK,
        /** Stands in where the guide of a task knows no way. */
        SPARE,
        /** Things to find once that are shown on every visit, without the player looking for them now. */
        COLLECTIBLE
    }

    /**
     * One guide's place in the order. Own the result: closing it gives the line back.
     *
     * @param owner the feature. Its own lines never wait for each other
     * @param changed called when {@link Line#waits} changed, except from within a call of the same owner: look for a
     *     way again, or take the line away
     */
    Line join(Id owner, Rank rank, Runnable changed);

    /** Whether a guide of a higher rank than this one leads now. */
    boolean outranked(Rank rank);

    @Experimental
    interface Line extends Subscription {
        /** Whether another guide leads that this one does not go before. Draw no line and ask for no ways meanwhile. */
        boolean waits();

        /**
         * Tells what looking for a way gave, at least every 10 ticks while there is a place to lead to. Call it before
         * drawing: a guide that has to give way takes its line away within the call.
         *
         * @param found false starts the two seconds after which others may lead
         * @return whether the line is this guide's now
         */
        boolean lead(boolean found);

        /** Whether the line is this guide's now, also for the two seconds without a way. */
        boolean leads();

        /** There is nothing to lead to any more: the next guide leads within the call. */
        void rest();
    }
}
