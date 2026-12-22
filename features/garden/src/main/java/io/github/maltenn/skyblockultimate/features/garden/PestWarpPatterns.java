package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class PestWarpPatterns {
    private PestWarpPatterns() {}

    /** Source: SkyHanni PestSpawn.kt (one, multiple); OBSERVED */
    static final TextPattern SPAWN = TextPattern.of("chat.garden.pest_spawned",
            "^\\w+! (?<amount>A|[1-9]) (?:.? )?Pests? (?:has appeared|have spawned) in "
                    + "(?:Plot - (?<plot>.+)|The Barn)!$",
            "GROSS! A  Pest has appeared in Plot - S 4!", "GROSS! A  Pest has appeared in The Barn!",
            "YUCK! 4  Pest have spawned in Plot - 14!", "YUCK! 4  Pest have spawned in The Barn!");

    /** Source: SkyHanni PestSpawn.kt (offline); OBSERVED */
    static final TextPattern OFFLINE = TextPattern.of("chat.garden.pest_spawned_offline",
            "^\\w+! While you were offline, (?:.? )?Pests? spawned in Plots (?<plots>.+)!$",
            "GROSS! While you were offline,  Pest spawned in Plots 12, 9, 5, 11 and 3!");
}
