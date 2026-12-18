package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ZonePatterns {
    private ZonePatterns() {}

    static final String CORE = "Crystal Nucleus";

    /** Source: SkyHanni features/misc/discordrpc/DiscordLocationKey.kt; OBSERVED */
    static final TextPattern ZONE = TextPattern.of("area.mining.hollows_zone",
            "(?<zone>Jungle|Mithril Deposits|Goblin Holdout|Precursor Remnants|Magma Fields|Crystal Nucleus)",
            "Jungle", "Mithril Deposits", "Goblin Holdout", "Precursor Remnants", "Magma Fields", CORE);
    static final List<TextPattern> ALL = List.of(ZONE);
}
