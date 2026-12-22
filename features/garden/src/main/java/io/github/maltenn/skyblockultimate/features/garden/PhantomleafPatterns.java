package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PhantomleafPatterns {
    private PhantomleafPatterns() {}

    private static final String PREFIX = "(?:\\[CROP] )?Phantomleaf: ";

    /** Source: SkyHanni PhantomleafSolver.kt poof; OBSERVED */
    static final TextPattern START = TextPattern.of("chat.garden.phantomleaf_start", PREFIX + "Poof! Try and find me!",
            "[CROP] Phantomleaf: Poof! Try and find me!", "Phantomleaf: Poof! Try and find me!");

    /** Source: SkyHanni PhantomleafSolver.kt found; OBSERVED */
    static final TextPattern FOUND = TextPattern.of("chat.garden.phantomleaf_found", PREFIX + "You found me!",
            "[CROP] Phantomleaf: You found me!", "Phantomleaf: You found me!");

    /** Source: SkyHanni PhantomleafSolver.kt failure; OBSERVED */
    static final TextPattern FAILED = TextPattern.of("chat.garden.phantomleaf_failed",
            PREFIX + "That's not me! Better luck next time!",
            "[CROP] Phantomleaf: That's not me! Better luck next time!",
            "Phantomleaf: That's not me! Better luck next time!");

    static final List<TextPattern> ALL = List.of(START, FOUND, FAILED);
}
