package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatSenderPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ProfileIconPatterns {
    private ProfileIconPatterns() {}

    private static final String NAME = "(?<name>[A-Za-z0-9_]{1,16})";

    /** Source: no reference; UNVERIFIED (☀ after a tab name). */
    static final TextPattern STRANDED_ICON = TextPattern.of("tab.profile_icons.stranded_icon", "☀", "☀");

    /** Source: SkyHanni AdvancedPlayerList.kt, TabListReader.kt, DungeonApi.kt, HypixelData.kt; OBSERVED.
     * The ☀ suffix is speculative, tracked separately above. */
    static final TextPattern PLAYER = TextPattern.of("tab.profile_icons.player",
            "\\[\\d+] (?:\\[[A-Za-z+]+] )?" + NAME + "(?: \\S*?(?<icon>♲|Ⓑ|" + STRANDED_ICON.regex() + "))?(?: .*)?",
            "[290] Skirtwearer ꀾ♲", "[14] ColombianoGood Ⓑ", "[441] Throwpo ♲", "[164] CalMWolfs ᛝ♲",
            "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)", "[218] nightdives", "[328] vayness ☠",
            "[281] [YOUTUBE] Remittal");

    static final TextPattern PUBLIC = ChatSenderPatterns.PUBLIC;
    static final TextPattern CHANNEL = ChatSenderPatterns.CHANNEL;
    static final TextPattern PRIVATE = ChatSenderPatterns.PRIVATE;

    static final List<TextPattern> ALL = List.of(PLAYER, STRANDED_ICON, PUBLIC, CHANNEL, PRIVATE);
}
