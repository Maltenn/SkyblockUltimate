package io.github.maltenn.skyblockultimate.api.alert;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/** Minecraft's own narrator, as far as the player may not know about it. */
@Experimental
public final class NarratorState {
    /** What is wrong and how to turn it off, while the narrator is on but muted by a volume slider. Absent otherwise. */
    public static final ValueKey<String> MUTED = ValueKey.of("pc.narrator_muted", String.class);

    private NarratorState() {}
}
