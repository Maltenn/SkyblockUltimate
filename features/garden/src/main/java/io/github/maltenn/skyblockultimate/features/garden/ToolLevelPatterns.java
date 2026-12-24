package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ToolLevelPatterns {
    /** Source: SkyHanni HoeLevelDisplay.kt (hoe.levels levelup-nocolor), Skysoft ProfitDropMessages.kt ("an"); OBSERVED */
    static final TextPattern CAPSULE = TextPattern.anchored("chat.garden.tool_capsule", "Tool Exp Capsule",
            "OVERFLOW! Your (?<tool>.+) has just dropped an? Tool Exp Capsule!",
            "OVERFLOW! Your Turing Sugar Cane Hoe Mk. III has just dropped a Tool Exp Capsule!");

    static final List<TextPattern> ALL = List.of(CAPSULE);

    private ToolLevelPatterns() {}
}
