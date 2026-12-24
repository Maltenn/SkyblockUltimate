package io.github.maltenn.skyblockultimate.features.world.relic;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class RelicPatterns {
    private RelicPatterns() {}

    /** Source: SkyHanni SpiderDenRelicPathfinder.kt misc.spider-relic.chat.found, Skyblocker Relics.java; OBSERVED */
    public static final TextPattern FOUND = TextPattern.anchored("chat.world.relic_found", "Relics",
            "\\s*\\+[\\d,]+ Coins! \\((?<found>\\d{1,3})/(?<total>\\d{1,3}) Relics\\)\\s*",
            "+10,000 Coins! (2/28 Relics)", "+10,000 Coins! (28/28 Relics)");
    /** Source: SkyHanni SpiderDenRelicPathfinder.kt misc.spider-relic.chat.duplicate, Skyblocker Relics.java; OBSERVED */
    public static final TextPattern ALREADY = TextPattern.anchored("chat.world.relic_already", "already found",
            "\\s*You['’]ve already found this relic!\\s*", "You've already found this relic!");
    /** Source: SkyHanni SpiderDenRelicPathfinder.kt misc.spider-relic.chat.duplicate; OBSERVED */
    public static final TextPattern ALL_FOUND = TextPattern.anchored("chat.world.relic_all", "all the relics",
            "\\s*You['’]ve already found all the relics!\\s*", "You've already found all the relics!");

    public static final List<TextPattern> ALL = List.of(FOUND, ALREADY, ALL_FOUND);
}
