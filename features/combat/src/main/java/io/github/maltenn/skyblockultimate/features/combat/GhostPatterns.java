package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class GhostPatterns {
    /** Source: SkyHanni GhostTracker.kt (itemdrop), drop list from its GhostDrops migration; OBSERVED */
    static final TextPattern DROP = TextPattern.anchored("chat.combat.ghost_drop", "RARE DROP!",
            "(?:\\p{Co} *)?RARE DROP! (?<item>Sorrow|Plasma|Volta|Ghostly Boots)"
                    + "(?: \\(\\+(?<mf>\\d[\\d,]{0,5})%? *(?:[✯\\p{Co}] *)?Magic Find\\))?",
            "RARE DROP! Sorrow (+210% \uE01A Magic Find)", "RARE DROP! Sorrow (+210 \uE01A Magic Find)",
            "RARE DROP! Sorrow (+183\uE01A Magic Find)", "RARE DROP! Plasma (+183\uE01A Magic Find)");

    /** Source: SkyHanni GhostTracker.kt (killcombo.end); OBSERVED */
    static final TextPattern COMBO = TextPattern.anchored("chat.combat.kill_combo_end", "Kill Combo has expired",
            "Your Kill Combo has expired! You reached a (?<combo>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3}|\\d{1,3}(?:\\.\\d{3}){1,3}) Kill Combo!",
            "Your Kill Combo has expired! You reached a 32 Kill Combo!",
            "Your Kill Combo has expired! You reached a 1,187 Kill Combo!");

    /** Source: SkyHanni GhostTracker.kt (bagofcash); OBSERVED */
    static final TextPattern BAG = TextPattern.anchored("chat.combat.ghost_bag_of_cash", "materialized",
            "The ghost's death materialized 1,000,000 coins from the mists!",
            "The ghost's death materialized 1,000,000 coins from the mists!");

    /** Source: SkyHanni GhostTracker.kt (tablist.bestiary, tablist.bestiarymax); OBSERVED */
    static final TextPattern BESTIARY = TextPattern.of("tab.combat.ghost_bestiary",
            "\\s*Ghost (?<level>\\d{1,2}|[IVX]{1,6}): (?:(?<kills>\\d[\\d,]{0,11})/"
                    + "(?<next>\\d[\\d,]{0,11})|(?<max>MAX))",
            " Ghost 21: 29,614/40,000", " Ghost 15: 12,449/12,500", " Ghost 25: MAX");

    /** Source: SkyHanni GhostTracker.kt (area check) and DiscordLocationKey.kt (sidebar location list); OBSERVED */
    static final TextPattern AREA = TextPattern.of("sidebar.combat.ghost_area", "The Mist", "The Mist");

    static final List<TextPattern> ALL = List.of(DROP, COMBO, BAG, BESTIARY, AREA);

    private GhostPatterns() {}
}
