package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BridgePatterns {
    private BridgePatterns() {}

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern GUILD_LINE = TextPattern.of("chat.bridge.guild_line",
            "(?<channel>Guild|Officer) > (?:[^\\s\\[\\]A-Za-z0-9_] )?(?:\\[[A-Za-zዞ][A-Za-z0-9ዞ+ -]*\\] )?"
                    + "(?<bot>[A-Za-z0-9_]{1,16})(?: \\[[^\\]]+\\])?: (?<body>.+)",
            "Guild > [MVP+] infave [Em]: CEMENT DRINKERS INCORPORATED",
            "Guild > ⚔ [MVP++] RealBacklight: !warp",
            "Guild > [MVP+] lrg89 [Iron]: h",
            "Guild > [MVP+] B2Square1 [IRON]: 700 to go",
            "Guild > [MVP++] Throwpo [IRON]: bat pet clueless",
            "Officer > [MVP+] Name [Officer]: text");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern BODY = TextPattern.of("chat.bridge.body",
            "(?<name>[^:»>]{1,32}?)(?<!(?i:\\bhttps?|\\bftps?))(?:: | » | > )(?<message>.+)",
            "Alex: hello", "Alex » hello", "Alex > hello", "Big Alex: hi there",
            "alex.dev: link https://example.com", "Alex: a: b");

    /** Source: no reference (any web address); UNVERIFIED */
    static final TextPattern LINK = TextPattern.of("chat.bridge.link", "https?://\\S+",
            "https://example.com/a?b=c", "http://example.com");

    static final List<TextPattern> ALL = List.of(GUILD_LINE, BODY, LINK);
}
