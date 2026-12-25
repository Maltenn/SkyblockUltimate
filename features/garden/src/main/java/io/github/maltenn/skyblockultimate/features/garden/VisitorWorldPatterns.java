package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class VisitorWorldPatterns {
    private VisitorWorldPatterns() {}

    /** Source: SkyHanni VisitorRewardWarning.kt (button name "Refuse Offer"); OBSERVED */
    static final TextPattern REFUSE = TextPattern.of("garden.visitor.refuse",
            "(?i)Refuse(?: Offer)?", "Refuse Offer", "Refuse");
    /** Source: SkyHanni GardenVisitorTooltip.kt, SkyHanni VisitorToolTipParserTest.kt, Skyblocker VisitorHelper.java; OBSERVED */
    static final TextPattern READY = TextPattern.of("garden.visitor.ready",
            "(?i)Click to give!?", "Click to give!");
    /** Source: SkyHanni GardenVisitorTooltipTest.kt; OBSERVED */
    static final TextPattern MISSING_ALL = TextPattern.of("garden.visitor.missing_all",
            "(?i)Missing items!?", "Missing items!");
    /** Source: SkyHanni VisitorListener.kt (NPC info item, last lore line), LogBookStats.kt; OBSERVED */
    static final TextPattern OFFERS_ACCEPTED = TextPattern.of("garden.visitor.offers_accepted",
            "Offers Accepted: (?<count>\\d{1,3}(?:,\\d{3})+|\\d{1,6})",
            "Offers Accepted: 0", "Offers Accepted: 21", "Offers Accepted: 1,021");
    /** Source: SkyHanni VisitorReward.kt display names; OBSERVED */
    static final TextPattern REWARD_TIER = TextPattern.of("garden.visitor.reward_tier",
            "(?<name>.+?) (?<tier>[IVX]{1,4})", "Dedication IV", "Cultivating I", "Replenish I", "Delicate V", "Harvest Harbinger V");
    /** Source: SkyHanni DropsStatisticsConfig.kt (◆ Music Rune I), ChatFilter.kt and GiftProfitTracker.kt rune names; OBSERVED */
    static final TextPattern RUNE = TextPattern.of("garden.visitor.rune",
            "◆ (?<name>.+)", "◆ Music Rune I", "◆ Ice Rune", "◆ Pestilence Rune I");
    /** Source: SkyHanni VisitorListener.kt (armor stand name "CLICK"), SkyHanni MobFilter.kt; OBSERVED */
    static final TextPattern CLICK = TextPattern.of("nametag.garden.click",
            "CLICK", "CLICK");
    /** Source: SkyHanni GardenVisitorChat.kt; OBSERVED */
    static final TextPattern VISITOR_ARRIVED = TextPattern.of("chat.garden.visitor_arrived",
            "(?<name>[^:]+?) has arrived on your Garden!", "Banker Broadjaw has arrived on your Garden!");
    /** Source: SkyHanni GardenVisitorChat.kt; OBSERVED */
    static final TextPattern VISITOR_PARTIAL = TextPattern.of("chat.garden.visitor_partial",
            "You gave some of the required items!", "You gave some of the required items!");
    /** Source: SkyHanni NpcVisitorFix.kt; OBSERVED */
    static final TextPattern BARN_SKIN = TextPattern.of("chat.garden.barn_skin",
            "Changing Barn skin to .+!", "Changing Barn skin to Default!", "Changing Barn skin to Mansion Heights!");
}
