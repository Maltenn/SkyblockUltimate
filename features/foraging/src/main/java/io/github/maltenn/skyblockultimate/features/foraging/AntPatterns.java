package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AntPatterns {
    /** Source: Skysoft QueenAntWarning.kt; OBSERVED */
    static final TextPattern ANTHILL = TextPattern.anchored("chat.foraging.anthill_destroyed", "anthill",
            "You destroyed an anthill, angering the ants inside!",
            "You destroyed an anthill, angering the ants inside!");
    /** Source: Skysoft QueenAntWarning.kt; OBSERVED */
    static final TextPattern QUEEN = TextPattern.of("foraging.queen_ant.name", "Queen Ant", "Queen Ant");

    static final List<TextPattern> ALL = List.of(ANTHILL, QUEEN);

    private AntPatterns() {}
}
