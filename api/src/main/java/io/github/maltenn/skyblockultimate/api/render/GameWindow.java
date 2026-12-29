package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** How the game window behaves beside the player's other windows. */
@Experimental
public interface GameWindow {
    /** While open, the game draws at most this many frames per second when another window has the focus. The lowest wins. */
    Subscription limitUnfocused(int framesPerSecond);

    /**
     * While open, full screen is a borderless window, as in plain Minecraft: other windows open over it and the
     * graphics card keeps its picture. The switch is made once per call. When the player later picks exclusive full
     * screen in the video settings, that stays and {@code pickedExclusive} runs.
     */
    Subscription borderless(Runnable pickedExclusive);
}
