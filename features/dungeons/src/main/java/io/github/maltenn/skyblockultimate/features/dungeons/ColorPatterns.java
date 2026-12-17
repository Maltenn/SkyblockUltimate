package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ColorPatterns {
    /** Source: Skyblocker ColorTerminal.java; OBSERVED */
    static final TextPattern SELECT = TextPattern.of("menu.dungeon.terminal_color",
            "Select all the (?<colour>[A-Z]+(?: [A-Z]+)*) items!? *",
            "Select all the RED items!", "Select all the LIGHT BLUE items!", "Select all the SILVER items! ");
    /** Source: Skyblocker SameColorTerminal.java; OBSERVED */
    static final TextPattern SAME = TextPattern.of("menu.dungeon.terminal_same_color",
            "Change all to same color!? *", "Change all to same color!", "Change all to same color ");
    static final List<TextPattern> ALL = List.of(SELECT, SAME);

    private ColorPatterns() {}
}
