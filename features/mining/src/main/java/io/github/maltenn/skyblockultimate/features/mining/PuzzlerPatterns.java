package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PuzzlerPatterns {
    private static final String PREFIX = "[NPC] Puzzler: ";

    /** Source: Skyblocker Puzzler.java, PuzzlerTest.java; OBSERVED */
    static final TextPattern CLUE = TextPattern.anchored("chat.mining.puzzler_clue", PREFIX,
            "\\[NPC] Puzzler: (?<arrows>[▲▶◀▼]{10})", PREFIX + "◀▲◀▲▲▶▶◀▲▼");

    static final List<TextPattern> ALL = List.of(CLUE);

    private PuzzlerPatterns() {}
}
