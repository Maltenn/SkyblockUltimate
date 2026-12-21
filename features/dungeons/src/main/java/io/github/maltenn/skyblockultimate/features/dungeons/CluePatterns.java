package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class CluePatterns {
    /** Fragment of "... Also, X has the reward ...". Source: Skyblocker ThreeWeirdos.java, Odin WeirdosSolver.kt; OBSERVED */
    static final TextPattern ALSO = TextPattern.of("chat.dungeon.weirdos.also",
            "(?i)^also,\\s*", "Also, ");
    /** Source: Skyblocker ThreeWeirdos.java; OBSERVED */
    static final TextPattern NAME = TextPattern.of("mob.dungeon.weirdo",
            "[A-Z][a-z]+", "Baxter");
    /** Filter for unparsed NPC lines. Source: Skyblocker ThreeWeirdos.java, Odin WeirdosSolver.kt; OBSERVED */
    static final TextPattern CLUE = TextPattern.of("chat.dungeon.weirdos.clue",
            "(?i).*(chest|reward|truth|lying|liar|lies).*",
            "The reward is not in my chest!", "The reward isn't in any of our chests.",
            "My chest doesn't have the reward. We are all telling the truth.",
            "My chest has the reward and I'm telling the truth!",
            "At least one of them is lying, and the reward is not in Baxter's chest!",
            "Both of them are telling the truth. Also, Baxter has the reward in their chest!",
            "One of us is telling the truth!", "One of the others is lying.", "Evan is telling the truth.",
            "They are both lying, the reward is in my chest!");
    /**
     * The six lines the reward holder says: the speaker's own chest has the reward.
     * Source: Skyblocker ThreeWeirdos.java (PATTERN), Odin WeirdosSolver.kt (solutions); OBSERVED
     */
    static final TextPattern ANSWER = TextPattern.of("chat.dungeon.weirdos.answer",
            "^(?:The reward is not in my chest!|The reward isn't in any of our chests[.!]?"
                    + "|My chest doesn't have the reward\\. We are all telling the truth[.!]?"
                    + "|My chest has the reward and I'm telling the truth!"
                    + "|At least one of them is lying, and the reward is not in (?<other>[A-Z][a-z]+)'s chest[.!]?"
                    + "|Both of them are telling the truth\\. Also, (?<owner>[A-Z][a-z]+) has the reward in their chest[.!]?)$",
            "The reward is not in my chest!", "The reward isn't in any of our chests.",
            "My chest doesn't have the reward. We are all telling the truth.",
            "My chest has the reward and I'm telling the truth!",
            "At least one of them is lying, and the reward is not in Baxter's chest!",
            "Both of them are telling the truth. Also, Baxter has the reward in their chest!");
    /**
     * The twelve lines the other two say: the speaker's chest is empty.
     * Source: Odin WeirdosSolver.kt (wrong); OBSERVED
     */
    static final TextPattern WRONG = TextPattern.of("chat.dungeon.weirdos.wrong",
            "^(?:One of us is telling the truth!|We are all telling the truth!|One of the others is lying\\."
                    + "|They are both telling the truth\\. The reward isn't in [A-Z][a-z]+'s chest\\."
                    + "|[A-Z][a-z]+ is telling the truth and the reward is in his chest\\."
                    + "|My chest doesn't have the reward\\. At least one of the others is telling the truth!"
                    + "|They are both telling the truth, the reward is in [A-Z][a-z]+'s chest\\."
                    + "|They are both lying, the reward is in my chest!|The reward is in my chest\\."
                    + "|The reward is not in my chest\\. They are both lying\\.|[A-Z][a-z]+ is telling the truth\\."
                    + "|My chest has the reward\\.)$",
            "One of us is telling the truth!", "They are both telling the truth. The reward isn't in Baxter's chest.",
            "We are all telling the truth!", "Hope is telling the truth and the reward is in his chest.",
            "My chest doesn't have the reward. At least one of the others is telling the truth!",
            "One of the others is lying.", "They are both telling the truth, the reward is in Mira's chest.",
            "They are both lying, the reward is in my chest!", "The reward is in my chest.",
            "The reward is not in my chest. They are both lying.", "Evan is telling the truth.",
            "My chest has the reward.");
    /** Puzzle name in the tab Puzzles widget. Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    static final TextPattern WEIRDOS = TextPattern.of("tab.dungeon.weirdos",
            "Three Weirdos", "Three Weirdos");
    /** Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    static final TextPattern TIC = TextPattern.of("tab.dungeon.tic",
            "Tic[ -]Tac[ -]Toe", "Tic Tac Toe");
    /** Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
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
    /** Page part of the "(1/3) Croesus" title. Source: Skyblocker CroesusHelper.java; OBSERVED */
    static final TextPattern PAGE = TextPattern.of("menu.croesus.page",
            "[1-9]/[1-9]", "1/3", "2/4", "1/1");

    private CluePatterns() {}
}
