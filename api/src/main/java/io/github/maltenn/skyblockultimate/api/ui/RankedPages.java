package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** The mod's own screen for a ranked list with details, behind {@code /sbu ap}. */
@Experimental
public interface RankedPages {
    /**
     * Opens the screen on the next tick, over an open menu of the server too, which is there again after it. Client
     * thread only. False without a game window.
     */
    boolean open(RankedPage page);
}
