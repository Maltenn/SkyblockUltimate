package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class PestWarpPatterns {
    private PestWarpPatterns() {}

    /** Source: SkyHanni PestSpawn.kt (one, multiple); OBSERVED. The pest icon is U+E07F, before that U+E018. */
    static final TextPattern SPAWN = TextPattern.of("chat.garden.pest_spawned",
            "^\\w+! (?<amount>A|[1-9]) (?:.? )?Pests? (?:has appeared|have spawned) in "
                    + "(?:Plot - (?<plot>.+)|The Barn)!$",
            "GROSS! A  Pest has appeared in Plot - S 4!", "GROSS! A  Pest has appeared in The Barn!",
            "GROSS! A \uE07F Pest has appeared in Plot - S 4!", "YUCK! 4 \uE018 Pest have spawned in The Barn!",
            "YUCK! 4  Pest have spawned in Plot - 14!", "YUCK! 4  Pest have spawned in The Barn!");

    /** Source: SkyHanni PestSpawn.kt (offline); OBSERVED */
    static final TextPattern OFFLINE = TextPattern.of("chat.garden.pest_spawned_offline",
            "^\\w+! While you were offline, (?:.? )?Pests? spawned in Plots (?<plots>.+)!$",
            "GROSS! While you were offline,  Pest spawned in Plots 12, 9, 5, 11 and 3!",
            "GROSS! While you were offline, \uE07F Pest spawned in Plots 12, 9, 5, 11 and 3!");
}
