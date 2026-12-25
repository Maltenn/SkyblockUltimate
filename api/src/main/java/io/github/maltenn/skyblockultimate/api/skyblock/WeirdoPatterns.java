package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/**
 * Three Weirdos clauses. Source of every clause: no reference; UNVERIFIED (Skyblocker and Odin read whole sentences, which
 * the solver tries first). Named forms preserve the other NPC's spelling.
 */
@Experimental
public enum WeirdoPatterns {
    SELF_HOLDS("self_holds", "(?:the reward|it) is in my chest|my chest has (?:the reward|it)",
            "It is in my chest", "My chest has the reward"),
    SELF_NOT("self_not", "(?:the reward|it) (?:is not|isn't) in my chest|my chest (?:does not|doesn't) have (?:the reward|it)",
            "It isn't in my chest", "My chest does not have it"),
    OTHER_HOLDS("other_holds", "(?:the reward|it) is in (?<other>(?-i:[A-Z][a-z]+))'s chest"
            + "|(?<owner>(?-i:[A-Z][a-z]+)) has (?:the reward|it)(?: in (?:his|her|their) chest)?",
            "The reward is in Mira's chest", "Evan has it in his chest"),
    OTHER_NOT("other_not", "(?:the reward|it) (?:is not|isn't) in (?<other>(?-i:[A-Z][a-z]+))'s chest"
            + "|(?<owner>(?-i:[A-Z][a-z]+)) (?:doesn't|does not) have (?:the reward|it)(?: in (?:his|her|their) chest)?",
            "It isn't in Mira's chest", "The reward is not in Evan's chest", "Mira doesn't have it in her chest"),
    NONE_HOLD("none_hold", "(?:the reward|it) (?:(?:isn't|is not) in any|is in none) of our chests|none of our chests (?:has|have) (?:the reward|it)",
            "It is in none of our chests", "None of our chests have the reward"),
    OTHER_TRUTHFUL("other_truthful", "(?<other>(?-i:[A-Z][a-z]+)) (?:is (?:telling the truth|truthful)|tells the truth)",
            "Mira is truthful", "Evan tells the truth"),
    OTHER_LYING("other_lying", "(?<other>(?-i:[A-Z][a-z]+)) (?:is (?:lying|a liar)|lies)",
            "Evan is a liar", "Mira lies"),
    BOTH_TRUTHFUL("both_truthful", "both of them (?:tell the truth|are (?:truthful|telling the truth))",
            "Both of them tell the truth", "Both of them are truthful"),
    ALL_TRUTHFUL("all_truthful", "(?:we are all|we're all|all of us are) (?:truthful|telling the truth)",
            "All of us are truthful", "We're all telling the truth"),
    SOME_LIAR("some_liar", "at least one of them (?:lies|is (?:lying|a liar))",
            "At least one of them lies", "At least one of them is a liar"),
    ONE_TRUTHFUL("one_truthful", "(?:at least )?one of us (?:tells the truth|is (?:truthful|telling the truth))",
            "One of us is truthful", "One of us tells the truth"),
    SELF_TRUTHFUL("self_truthful", "i(?: am|'m) (?:truthful|telling the truth)",
            "I am truthful", "I'm telling the truth");

    /** Source: Skyblocker ThreeWeirdos.java (its six answer lines are examples); OBSERVED */
    public static final TextPattern NPC = TextPattern.anchored("chat.dungeon.weirdos.npc", "[NPC] ",
            "^\\[NPC\\] (?<npc>[A-Z][a-z]+): (?<text>.+)$",
            "[NPC] Baxter: My chest doesn't have the reward. We are all telling the truth.",
            "[NPC] Hope: The reward isn't in any of our chests.",
            "[NPC] Mira: Evan lies!", "[NPC] Evan: I am truthful.",
            "[NPC] Baxter: The reward is not in my chest!",
            "[NPC] Baxter: My chest has the reward and I'm telling the truth!",
            "[NPC] Hope: At least one of them is lying, and the reward is not in Baxter's chest!",
            "[NPC] Hope: Both of them are telling the truth. Also, Baxter has the reward in their chest!");
    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    public static final TextPattern SOLVED = TextPattern.anchored("chat.dungeon.weirdos.solved", "PUZZLE SOLVED!",
            "^PUZZLE SOLVED! (?<player>\\w+) wasn't fooled by (?<npc>[A-Z][a-z]+)!.*",
            "PUZZLE SOLVED! Player1 wasn't fooled by Mira!", "PUZZLE SOLVED! Alex wasn't fooled by Baxter! Good job!");
    /** Source: Odin PuzzleSolvers.kt (proves the "PUZZLE FAIL! <name>" start only); OBSERVED */
    public static final TextPattern FAILED = TextPattern.anchored("chat.dungeon.weirdos.failed", "PUZZLE FAIL!",
            "^PUZZLE FAIL! (?<player>\\w+) was fooled by (?<npc>[A-Z][a-z]+)!.*",
            "PUZZLE FAIL! Player2 was fooled by Evan!");

    private final TextPattern pattern;

    WeirdoPatterns(String key, String regex, String... examples) {
        pattern = TextPattern.of("chat.dungeon.weirdos.clause." + key, "(?i)^(?:" + regex + ")$", examples);
    }

    public TextPattern pattern() {
        return pattern;
    }
}
