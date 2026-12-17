package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Unverified until a run captures both leap items, deaths and disconnects. */
final class LeapPatterns {
    static final TextPattern TITLE = TextPattern.of("menu.dungeon.spirit_leap",
            "Spirit Leap|Teleport to Player", "Spirit Leap", "Teleport to Player");
    static final TextPattern UNAVAILABLE = TextPattern.of("menu.dungeon.leap_unavailable",
            "(?i).*?\\b(?<status>dead|offline)\\b.*", "This player is dead!", "Player2 is currently offline.");
    static final TextPattern TEAMMATE = TextPattern.of("tab.dungeon.teammate",
            "(?:\\[\\d+]\\s+)?(?:\\[[A-Za-z+]+]\\s+)?(?<name>\\w{1,16})[^\\w:()]{1,16}"
                    + "\\((?<role>Archer|Berserk|Healer|Mage|Tank|DEAD|EMPTY)(?: (?<level>[IVXL]+))?\\)",
            "[312] [MVP+] Player1 ♲ (Mage L)", "Player2 (Tank XL)", "Player3 (DEAD)", "[88] Player4 (Archer)");
    static final TextPattern LEAPED = TextPattern.anchored("chat.dungeon.leaped", "teleported to ",
            "You have teleported to (?<player>\\w{1,16})!", "You have teleported to Player2!",
            "You have teleported to Ice_Mage!");

    private LeapPatterns() {}
}
