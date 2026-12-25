package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/**
 * Chat of the presents hidden in Hypixel's lobbies in December. Source: SkyHanni PresentWaypoints.kt; OBSERVED. It has
 * the expression but no example of a found present: ours are made from it.
 */
@Experimental
public final class LobbyPatterns {
    public static final TextPattern PRESENT = TextPattern.anchored("chat.lobby.present", "present!",
            "\\s*You found a[^:]{0,60}present! \\((?<found>\\d+)/(?<total>\\d+)\\)\\s*",
            "You found a present! (3/40)", "You found another present! (4/40)");
    public static final TextPattern PRESENT_AGAIN = TextPattern.anchored("chat.lobby.present_again", "already found",
            "\\s*You have already found this present!\\s*", "You have already found this present!");
    public static final TextPattern PRESENTS_ALL = TextPattern.anchored("chat.lobby.presents_all", "all the presents",
            "\\s*Congratulations! You found all the presents in every lobby!\\s*",
            "Congratulations! You found all the presents in every lobby!");

    public static final List<TextPattern> ALL = List.of(PRESENT, PRESENT_AGAIN, PRESENTS_ALL);

    private LobbyPatterns() {}
}
