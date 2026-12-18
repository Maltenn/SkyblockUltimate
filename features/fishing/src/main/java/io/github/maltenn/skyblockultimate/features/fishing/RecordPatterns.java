package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RecordPatterns {
    private RecordPatterns() {}

    /** Source: Feesh TreasureCatchPublisher.kt, TreasureCatchEvent.kt; OBSERVED */
    static final TextPattern JUNK = TextPattern.anchored("chat.fishing.junk_catch", "CATCH!",
            // Feesh's leading glyph is optional here to allow stripped lines.
            "(?:\\S )?(?<grade>(?:GOOD|GREAT|OUTSTANDING) JUNK|MUSICAL) CATCH!(?: .{1,120})?",
            "GOOD JUNK CATCH! You caught a Rusty Coin!",
            "♪ MUSICAL CATCH! You caught a Music Disc - Cat!",
            // Our examples for the other two supported junk grades.
            "GREAT JUNK CATCH! You caught a Rusty Coin!",
            "OUTSTANDING JUNK CATCH! You caught a Rusty Coin!");

    /** Source: SkyHanni SharkFishCounter.kt, Feesh FishingFestivalTracker.kt; OBSERVED */
    static final TextPattern FESTIVAL_ENDED = TextPattern.anchored("chat.fishing.festival_ended",
            "The festival has concluded!",
            // Optional glyph, colon and closing sentence are our variants.
            "(?:\\S )?FISHING FESTIVAL:? The festival has concluded!(?: Time to dry off and repair your rods!)?",
            "FISHING FESTIVAL The festival has concluded! Time to dry off and repair your rods!");

    static final List<TextPattern> ALL = List.of(JUNK, FESTIVAL_ENDED);
}
