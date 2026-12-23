package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Clean lore in the Hub Selector. */
@Experimental
public final class HubPatterns {
    private HubPatterns() {}

    public static final TextPattern PLAYERS = TextPattern.anchored("hub.selector.players", "Players:",
            "Players: ([0-9]+)/([0-9]+)", "Players: 54/60", "Players: 60/60");
    public static final TextPattern HERE = TextPattern.of("hub.selector.here", "Already connected!", "Already connected!");
}
