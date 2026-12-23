package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/**
 * Lore of the Island NPCs menu, without colours. SkyHanni HighlightPlaceableNpcs.kt has patterns but
 * no example strings, so the examples here are built from those patterns; OBSERVED, pattern only.
 */
@Experimental
public final class IslandNpcPatterns {
    private IslandNpcPatterns() {}

    private static final String NUMBER = "-?(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?";

    /** The NPC already stands here. Islands have negative coordinates; signs and separators are ours. */
    public static final TextPattern LOCATION = TextPattern.of("lore.island_npcs.location",
            "Location: \\[" + NUMBER + ", " + NUMBER + ", " + NUMBER + "]",
            "Location: [12, 100, 7]", "Location: [-12, 100, -7]", "Location: [1,024, 100, -1,024]");
    public static final TextPattern SET = TextPattern.of("lore.island_npcs.set",
            "Click to set the location of this NPC!", "Click to set the location of this NPC!");
    /** The last line of a wrapped sentence. */
    public static final TextPattern SPAWN = TextPattern.of("lore.island_npcs.spawn", "location!", "location!");
}
