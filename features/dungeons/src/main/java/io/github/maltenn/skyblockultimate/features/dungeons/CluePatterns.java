package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class CluePatterns {
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ALSO = TextPattern.of("chat.dungeon.weirdos.also",
            "(?i)^also,\\s*", "Also, ");
    /** Source: Skyblocker ThreeWeirdos.java; OBSERVED */
    static final TextPattern NAME = TextPattern.of("mob.dungeon.weirdo",
            "[A-Z][a-z]+", "Baxter");
    /** Source: Skyblocker ThreeWeirdos.java; OBSERVED */
    static final TextPattern CLUE = TextPattern.of("chat.dungeon.weirdos.clue",
            "(?i).*(chest|reward|truth|lying|liar|lies).*",
            "The reward is not in my chest!", "The reward isn't in any of our chests.",
            "My chest doesn't have the reward. We are all telling the truth.",
            "My chest has the reward and I'm telling the truth!",
            "At least one of them is lying, and the reward is not in Baxter's chest!",
            "Both of them are telling the truth. Also, Baxter has the reward in their chest!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern WEIRDOS = TextPattern.of("tab.dungeon.weirdos",
            "Three Weirdos", "Three Weirdos");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern TIC = TextPattern.of("tab.dungeon.tic",
            "Tic[ -]Tac[ -]Toe", "Tic Tac Toe");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern QUIZ = TextPattern.of("tab.dungeon.quiz",
            "Quiz|Trivia", "Quiz");
    /** Source: SkyHanni CrashOnTttFail.kt; OBSERVED */
    static final TextPattern LOST = TextPattern.of("chat.dungeon.tic_loss",
            "(?i).*tic[ -]tac[ -]toe.*", "Webhead1104 lost Tic Tac Toe! Yikes!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern BLAZE = TextPattern.of("chat.dungeon.blaze_loss",
            "(?i).*blaze.*", "Player1 killed a Blaze in the wrong order! Yikes!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PET = TextPattern.of("pet.dungeon.phoenix",
            "(?i).*phoenix.*", "Phoenix");
    /** Source: Skyblocker CroesusHelper.java; OBSERVED */
    static final TextPattern PAGE = TextPattern.of("menu.croesus.page",
            "[1-3]/[1-3]", "1/3");

    private CluePatterns() {}
}
