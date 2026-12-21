package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class LeapPatterns {
    /** Source: SkyHanni DungeonSpiritLeapOverlay.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.spirit_leap",
            "Spirit Leap|Teleport to Player", "Spirit Leap", "Teleport to Player");
    /** Source: Skyblocker LeapOverlay.java (lore contains dead or offline); OBSERVED */
    static final TextPattern UNAVAILABLE = TextPattern.of("menu.dungeon.leap_unavailable",
            "(?i).*?\\b(?<status>dead|offline)\\b.*", "This player is dead!", "Player2 is currently offline.");
    /** Source: SkyHanni DungeonApi.kt, Skyblocker DungeonPlayerManager.java; OBSERVED */
    static final TextPattern TEAMMATE = TextPattern.of("tab.dungeon.teammate",
            "(?:\\[\\d+]\\s+)?(?:\\[[^\\]]+]\\s+)?(?<name>\\w{1,16})\\s+[^:()]{0,32}"
                    + "\\((?<role>Archer|Berserk|Healer|Mage|Tank|DEAD|EMPTY)(?: (?<level>[IVXLCDM0]+))?\\)",
            "[312] [MVP+] Player1 ♲ (Mage L)", "[319] Empa_ α (Mage XXXIV)", "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)",
            "[273] Ovi_1 Ӄ (Mage XXXVI)", "[273] Ovi_1 Ӄ (DEAD)", "Player2 (Tank XL)", "Player3 (DEAD)", "[88] Player4 (Archer)");
    /** Source: Odin LeapMenu.kt; OBSERVED */
    static final TextPattern LEAPED = TextPattern.anchored("chat.dungeon.leaped", "teleported to ",
            "You have teleported to (?<player>\\w{1,16})!", "You have teleported to Player2!",
            "You have teleported to Ice_Mage!");

    private LeapPatterns() {}
}
