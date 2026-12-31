package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** The menu where the player clicks what they do now ({@link io.github.maltenn.skyblockultimate.api.skyblock.Doing}). */
@Experimental
public interface ActivityMenu {
    /** Opens it once the chat is gone. Client thread only. False without a game window. */
    boolean open();
}
