package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class SkillBuyerPatterns {
    /** Source: live 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.alchemy.wisdom; VERIFIED */
    static final TextPattern WISDOM = TextPattern.of("menu.skill_buyer.wisdom",
            "\\s*(?:[^\\w\\s]\\s*)?(?<skill>Alchemy|Carpentry) Wisdom +(?<value>[0-9]{1,4}(?:\\.[0-9]+)?)\\s*",
            " ☯ Alchemy Wisdom 49", " ☯ Carpentry Wisdom 28", "  Alchemy Wisdom 34.55", " Carpentry Wisdom 0");

    private SkillBuyerPatterns() {}
}
