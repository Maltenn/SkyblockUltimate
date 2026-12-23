package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** The mod's own screen for saved marks, the one behind {@code /sbu waypoint edit}. */
@Experimental
public interface MarkEditor {
    /** Opens the screen once the chat is gone. Client thread only. False without a game window. */
    boolean open(MarkList list);
}
