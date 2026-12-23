package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * The mod's own screen for a list the player keeps, the one behind {@code /sbu waypoint edit},
 * {@code /sbu room edit} and {@code /sbu todo edit}.
 */
@Experimental
public interface ListEditor {
    /** Opens the screen once the chat is gone. Client thread only. False without a game window. */
    boolean open(EditList list);
}
