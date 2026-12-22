package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class ProfilePatterns {
    private static final String NAME = "(?<skill>Farming|Mining|Combat|Fishing|Foraging|Enchanting|Alchemy|Carpentry|Taming|Hunting|Runecrafting|Social)";
    private static final String PREFIX = " *" + NAME + "(?: +(?<level>[0-9]{1,3}))? *: *";
    private static final String NUMBER = "[0-9][0-9,]{0,20}(?:\\.[0-9]+)?[kKmMbB]?";
    private static final String XP = "(?<have>" + NUMBER + ")/(?<need>" + NUMBER + ")";

    /** OBSERVED SkyHanni SkillApi.kt, Your Skills inventory reader. */
    static final TextPattern MENU = TextPattern.of("menu.profile.skill",
            NAME + "(?: (?<level>[IVXL]{1,8}|[0-9]{1,3}))?", "Mining LIV", "Farming 60", "Taming XXIV", "Hunting");
    /** OBSERVED SkyHanni CollectionApi.kt counter.new. */
    static final TextPattern COUNTER = TextPattern.of("menu.profile.skill_counter", " *" + XP,
            "                          5,141,173.2/5.5M", "                          155,082/250k",
            "  3,820,341/1M", "43,649/50k", "4,265,007/50", "20/20");
    /** OBSERVED SkyHanni SkillApi.kt skill.menu.maxreached. */
    static final TextPattern MAX = TextPattern.of("menu.profile.skill_max", "Max Skill level reached!", "Max Skill level reached!");
    /** OBSERVED SkyHanni SkillApi.kt skill.tab.colorless and Skyblocker SkillsWidget.java. */
    static final TextPattern TAB = TextPattern.of("tab.profile.skill", PREFIX + "(?<percent>[0-9]+(?:\\.[0-9]+)?)%?",
            " Farming 35: 12.4%", "Mining 45: 23.1%", "Mining 45: 23.1", " Hunting: 1%");
    /** OBSERVED SkyHanni SkillApi.kt skill.tab.max.colorless. */
    static final TextPattern TAB_MAX = TextPattern.of("tab.profile.skill_max", PREFIX + "MAX%?",
            " Farming 60: MAX", " Mining 60: MAX", "Farming 50: MAX");
    /** OBSERVED SkyHanni SkillApi.kt skill.tab.nopercent.colorless. */
    static final TextPattern FRACTION = TextPattern.of("tab.profile.skill_nopercent", PREFIX + XP,
            " Mining 14: 22,922/75k", " Combat 49: 7,678/4M", " Hunting: 12/1.2B");
    public static final List<TextPattern> ALL = List.of(MENU, COUNTER, MAX, TAB, TAB_MAX, FRACTION, NetWorthPatterns.SOULBOUND);
}
