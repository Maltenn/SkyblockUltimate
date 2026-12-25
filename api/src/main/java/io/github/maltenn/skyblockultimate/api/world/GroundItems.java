package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Set;

/**
 * The dropped items around the player, whoever they belong to. Items without SkyBlock data, invisible ones and
 * ones a server shows off (hanging still in the air or riding a stand) are left out.
 */
@Experimental
public interface GroundItems {
    /** How far away items are read, in blocks. */
    int RANGE = 16;

    /** Turns reading on until the returned subscription is closed. */
    Subscription need();

    /** Items from the latest read, nearest first, at most 64. Read a few times a second. */
    List<GroundItem> current();

    /** For a feature that names some dropped items itself. Others that label drops leave those alone, so no drop has two names. */
    default Labels label() {
        return ids -> {};
    }

    /** Entity ids some feature names already. The same set until it changes. */
    default Set<Integer> labelled() { return Set.of(); }

    /** The items one feature names. Closing it gives them up. */
    @Experimental
    @FunctionalInterface
    interface Labels extends Subscription {
        /** Replaces the entity ids this feature names now. */
        void set(Set<Integer> ids);

        @Override
        default void close() {
            set(Set.of());
        }
    }

    /** Whether dropped items can be read this session. */
    default boolean available() { return false; }
}
