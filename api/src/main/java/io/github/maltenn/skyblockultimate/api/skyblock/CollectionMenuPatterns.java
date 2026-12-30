package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Lore of the Collections menus, as in the live recording of 2026-12-14. */
@Experimental
public final class CollectionMenuPatterns {
    private static final String AMOUNT = "[0-9][0-9,]*(?:\\.[0-9]+)?[kKmMbB]?";

    private CollectionMenuPatterns() {}

    /** Source: recording 2026-12-14; VERIFIED */
    public static final TextPattern NAME = TextPattern.of("menu.everyday.collection_name",
            "(?<name>\\S.*?)(?: (?<tier>[IVXLCDM]+))?", "Sand VII", "Nether Wart XII", "Bonzo");
    /** Source: recording 2026-12-14, SkyHanni CollectionApi.kt; VERIFIED */
    public static final TextPattern NEXT = TextPattern.of("lore.everyday.collection_next",
            "Progress to (?<name>\\S.*) (?<tier>[IVXLCDM]+): (?<percent>[0-9]+(?:\\.[0-9]+)?)%",
            "Progress to Sand VIII: 57.5%", "Progress to The Professor I: 72%");
    /** Source: recording 2026-12-14; VERIFIED */
    public static final TextPattern COUNT = TextPattern.of("lore.everyday.collection_count",
            " *(?<have>" + AMOUNT + ")/(?<need>" + AMOUNT + ")",
            "                          14,375/25k", "                          51,304/100");
    /** Source: recording 2026-12-14; VERIFIED. The lower case form is from SkyHanni CollectionApi.kt. */
    public static final TextPattern TOTAL = TextPattern.of("lore.everyday.collection_total",
            "Total [Cc]ollected: (?<have>[0-9][0-9,]*)", "Total Collected: 51,304", "Total collected: 261,390");
    /** Source: recording 2026-12-14; VERIFIED */
    public static final TextPattern COOP = TextPattern.of("lore.everyday.collection_coop",
            "Co-op Contributions:", "Co-op Contributions:");
    /** Source: recording 2026-12-14, SkyHanni CollectionApi.kt playercounter.new; VERIFIED */
    public static final TextPattern MEMBER = TextPattern.of("lore.everyday.collection_member",
            "(?:\\[[^]]+] )?[^ :]{2,16}: (?<have>" + AMOUNT + ")", "[MVP+] Player15: 1.4M", "Player12: 0");
    /** Source: recording 2026-12-14; VERIFIED */
    public static final TextPattern REWARDS = TextPattern.of("lore.everyday.collection_rewards",
            "(?:.+ [IVXLCDM]+ )?Rewards:", "Sand VIII Rewards:", "Rewards:");

    public static final List<TextPattern> ALL = List.of(NAME, NEXT, COUNT, TOTAL, COOP, MEMBER, REWARDS);
}
