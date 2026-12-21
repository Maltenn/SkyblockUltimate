package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MobTypePatterns {
    // Legacy glyphs ☮ ♆ ⚙ ♣ ✰ come from Feesh's captured sea creature tags. They have no MobType yet,
    // so a tag with them matches and they are reported as unknown glyphs instead of failing silently.
    /** Source: SkyHanni MobFilter.kt (mobType group, Jerry tags), HideMobNames.kt, DungeonLividFinder.kt; SBO OverlayExamples.kt; Feesh EntityUtils.kt; OBSERVED */
    static final TextPattern TAG = TextPattern.of("mob.combat.type_icons",
            "(?:﴾ +)?(?:\\[Lv(?<level>\\d{1,9})] +)?"
                    + "(?<icons>[\uE070-\uE08F\uE018⚓♃✿☃☮♆⚙♣✰]+) +(?<rest>\\S.*)",
            "[Lv1] \uE084 Graveyard Zombie 100/100❤",
            "[Lv30] \uE084 Crypt Ghoul 2,000/2,000❤",
            "[Lv1] \uE084 Zombie Villager 120/120❤",
            "[Lv10] ⚓♃ Sea Guardian 4,250/5,000",
            "[Lv10] ⚓♃ Sea Guardian 4,250/5,000\uE010",
            "[Lv1] \uE080\uE088\uE07B Throwpo's Green Jerry 3 Hits",
            "[Lv1] \uE080\uE088\uE07B RecluseFang's Green Jerry 3 Hits",
            "[Lv1] \uE080\uE088\uE07B aThunderblade73's Green Jerrya 7 Hits",
            "[Lv1] \uE080\uE088\uE077 aThunderblade73's Golden Jerrya 7 Hits",
            "﴾ \uE07B\uE073 Livid 7M❤ ﴿",
            "[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 100M/100M❤ \uE01A",
            "[Lv1] ⚓☮ Squid 100/100❤",
            "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯✯Ж",
            "[Lv250] ♆✰☮ Jawbus Follower 3M/3M❤");

    static final List<TextPattern> ALL = List.of(TAG);
}
