package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RodPartPatterns {
    private RodPartPatterns() {}

    /** Source: Feesh RodPartUtils.kt; OBSERVED. Examples built from Feesh's regex and docs/game names. */
    static final TextPattern PART = TextPattern.of("lore.fishing.rod_part",
            "(?<icon>[\u0DAE\uAA03\u0FC9]) (?:(?<empty>Hook|Line|Sinker) NONE|(?<name>.+ (?<type>Hook|Line|Sinker)))",
            "\u0DAE Hook NONE", "\uAA03 Line NONE", "\u0FC9 Sinker NONE", "\u0DAE Treasure Hook",
            "\u0DAE Common Hook", "\uAA03 Speedy Line", "\u0FC9 Junk Sinker", "\u0FC9 Hotspot Sinker");

    static final List<TextPattern> ALL = List.of(PART);
}
