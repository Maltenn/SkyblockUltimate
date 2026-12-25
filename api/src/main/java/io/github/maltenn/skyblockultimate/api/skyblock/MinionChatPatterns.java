package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@Experimental
public final class MinionChatPatterns {
    private MinionChatPatterns() {}

    /** SkyHanni looks for this inside the line, so more may follow it. */
    public static final TextPattern PICKED_UP = TextPattern.anchored("chat.minion.picked_up", "You picked up a minion",
            "You picked up a minion!.*", "You picked up a minion!");
}
