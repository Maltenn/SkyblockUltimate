package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MiningWeightPatterns {
    private static final String NUMBER = "[0-9][0-9,]{0,20}(?:\\.[0-9]+)?";

    /** Source: SkyHanni SkillExperience.kt inventory; VERIFIED in our recordings. */
    static final TextPattern SKILL = TextPattern.anchored("menu.mining.weight_skill", "Mining ",
            "Mining (?<level>[IVXL]{1,8}|[0-9]{1,2})", "Mining LIV", "Mining XXIV", "Mining I", "Mining 54");

    /** Source: SkyHanni CollectionApi.kt counter.new; VERIFIED in our recordings. */
    static final TextPattern COUNTER = TextPattern.anchored("menu.mining.weight_counter", "/",
            " *(?<have>" + NUMBER + ")/(?<need>" + NUMBER + "[kKmMbB]?)",
            "                          5,141,173.2/5.5M", "                          155,082/250k",
            "  3,820,341/1M", "43,649/50k", "4,265,007/50", "20/20");

    /** Source: SkyHanni CollectionApi.kt singlecounter.new; VERIFIED in our recordings. */
    static final TextPattern TOTAL = TextPattern.anchored("menu.mining.weight_total", "ollected: ",
            "Total [Cc]ollected: (?<amount>[0-9][0-9,]{0,20})",
            "Total Collected: 1,371,960", "Total collected: 277,252", "Total Collected: 2,012,418");

    /** Source: SkyHanni CollectionApi.kt literal; VERIFIED in our recordings. */
    static final TextPattern COOP = TextPattern.anchored("menu.mining.weight_coop", "Co-op Contributions:",
            "Co-op Contributions:", "Co-op Contributions:");

    /** Source: SkyHanni CollectionApi.kt playercounter.new; VERIFIED in our recordings. */
    static final TextPattern MEMBER = TextPattern.anchored("menu.mining.weight_member", ": ",
            "(?:\\[[^\\]]+\\] +)?(?<name>[A-Za-z0-9_]{1,16}): (?<amount>" + NUMBER + "[kKmMbB]?)",
            "[MVP+] Steve: 1.4M", "[VIP] Alex: 0", "Notch: 322", "[YOUTUBE] Steve: 10.3k",
            "[MVP++] Alex: 123.7k");

    /** Source: SkyHanni SkillApi.kt skill.menu.maxreached; VERIFIED in our recordings (other skills). */
    static final TextPattern MAX = TextPattern.anchored("menu.mining.weight_skill_max", "Max Skill level reached!",
            "Max Skill level reached!", "Max Skill level reached!");

    /** Source: SkyHanni SkillApi.kt onUpdateMax; VERIFIED in our recordings (other skills). The line under MAX. */
    static final TextPattern REACHED = TextPattern.of("menu.mining.weight_skill_reached",
            " *(?<total>" + NUMBER + ")", "                      123,456,789.1", "120,000,000");

    static final List<TextPattern> ALL = List.of(SKILL, COUNTER, TOTAL, COOP, MEMBER, MAX, REACHED);
}
