package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SafariPatterns {
    private SafariPatterns() {}

    private static final String MOB = "(?:\\p{Co} )?\\[MOB] Hideyho: ";

    /** Source: SkyHanni HideyhoFinder.kt first-found; OBSERVED */
    static final TextPattern FIRST_FOUND = TextPattern.anchored("foraging.hideyho.first_found", "Hideyho",
            MOB + "Hehe, you found me!?", "[MOB] Hideyho: Hehe, you found me!");
    /** Source: SkyHanni HideyhoFinder.kt begin-hiding; OBSERVED */
    static final TextPattern HIDING = TextPattern.anchored("foraging.hideyho.hiding", "Hideyho",
            MOB + "No peeking!?", "[MOB] Hideyho: No peeking!");
    /** Source: SkyHanni HideyhoFinder.kt found-after-hiding; OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("foraging.hideyho.found", "Hideyho",
            MOB + "Aah! You found me!?", "[MOB] Hideyho: Aah! You found me!");
    /**
     * Source: SkyHanni 9.8.0 ScoreboardPattern.kt captured-mobs; OBSERVED. SkyHanni has removed that file since, so it
     * could not be checked again on 2026-12-24.
     */
    static final TextPattern CAPTURED = TextPattern.of("foraging.safari.captured",
            "Captured Mobs: (?<count>[0-9]+(?:,[0-9]{3})*)",
            "Captured Mobs: 0", "Captured Mobs: 14", "Captured Mobs: 1,204");
    /** Source: Skysoft SafariCritterDetector.kt and Skyblocker SafariGlowAdder.java (shape); OBSERVED */
    static final TextPattern TAG = TextPattern.of("foraging.safari.tag",
            "\\p{Co} (?:(?<sparkling>(?i:SPARKLING)) )?+(?<name>(?! )[A-Za-z0-9 .'’&-]{1,40})(?<! )",
            "\uE087 Strongarm", "\uE087 SPARKLING Gimmiegold", "\uE087 Hideyho");

    static final List<TextPattern> ALL = List.of(FIRST_FOUND, HIDING, FOUND, CAPTURED, TAG);
}
