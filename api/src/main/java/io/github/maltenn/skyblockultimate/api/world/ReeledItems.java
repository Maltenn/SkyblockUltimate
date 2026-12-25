package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;

/**
 * The items the player just reeled in: dropped items that appeared where their own hook was, at the
 * moment it was pulled in. Other players' catches and items that already lay there are left out, and
 * so are items without SkyBlock data, except {@link ReeledItem#COINS coins}. The game does not say whose an item is, so this is a close match,
 * not proof.
 */
@Experimental
public interface ReeledItems {
    /** Turns reading on until the returned subscription is closed. */
    Subscription need();

    /** Items still in the world, oldest first, for at most five seconds each. Read once per tick. */
    List<ReeledItem> current();

    /** Whether dropped items can be read this session. */
    default boolean available() { return false; }
}
