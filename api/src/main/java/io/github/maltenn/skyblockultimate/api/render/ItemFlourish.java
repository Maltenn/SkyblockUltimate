package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * Local drawing only. Requests the vanilla totem animation, one at a time, without
 * restarting an active animation. Sends nothing to the server and plays no sound.
 */
@Experimental
public interface ItemFlourish {
    void play(Request request);

    default boolean available() {
        return false;
    }

    /**
     * When worn, prefer the player's real helmet stack if its SkyBlock id equals itemId.
     * Otherwise try the item picture, then fallbackId. Item and particles are independent.
     */
    @Experimental
    record Request(String itemId, String fallbackId, boolean worn, boolean item, boolean particles) {}
}
