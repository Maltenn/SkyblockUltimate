package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@io.github.maltenn.skyblockultimate.api.annotation.Experimental
public final class DojoPatterns {
    public static final String UNDEAD = "\uE084";
    public static final java.util.Set<String> TESTS = java.util.Set.of(
            "Force", "Stamina", "Mastery", "Discipline", "Swiftness", "Control", "Tenacity");
    private static final String TEST_NAMES = "(?<test>" + String.join("|", new java.util.TreeSet<>(TESTS)) + ")";

    /** Source: Skyblocker DojoManager.java START_MESSAGE; OBSERVED */
    public static final TextPattern START = TextPattern.anchored("chat.combat.dojo_start", "Master Tao",
            "\\[NPC\\] Master Tao: Ahhh, here we go! Let's get you into the Arena\\.",
            "[NPC] Master Tao: Ahhh, here we go! Let's get you into the Arena.");

    /** Source: Skyblocker DojoManager.java TEST_OF_PATTERN; OBSERVED */
    public static final TextPattern TEST = TextPattern.anchored("chat.combat.dojo_test", "Test of",
            "\\s*Test of " + TEST_NAMES + " OBJECTIVES\\s*",
            "                    Test of Force OBJECTIVES",
            "Test of Tenacity OBJECTIVES",
            "  Test of Swiftness OBJECTIVES  ");

    /** Source: Skyblocker DojoManager.java CHALLENGE_FINISHED_REGEX; OBSERVED */
    public static final TextPattern END = TextPattern.anchored("chat.combat.dojo_end", "CHALLENGE",
            "\\s*CHALLENGE (?<result>COMPLETED|FAILED)\\s*",
            "                 CHALLENGE COMPLETED",
            "  CHALLENGE FAILED");

    /** Source: Skyblocker Area.java, Skysoft SkyBlockLocationCatalog.kt DOJO (Arena suffix UNVERIFIED); OBSERVED */
    public static final TextPattern AREA = TextPattern.of("sidebar.combat.dojo_area",
            "(?:⏣ )?Dojo(?: Arena)?",
            "Dojo",
            "⏣ Dojo",
            "Dojo Arena");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt dojochallenge; OBSERVED */
    public static final TextPattern CHALLENGE = TextPattern.of("sidebar.combat.dojo_challenge",
            "Challenge: " + TEST_NAMES + "",
            "Challenge: Force",
            "Challenge: Mastery");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt dojodifficulty; OBSERVED */
    public static final TextPattern DIFFICULTY = TextPattern.of("sidebar.combat.dojo_difficulty",
            "Difficulty: (?<difficulty>\\w+)",
            "Difficulty: Easy");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt dojopoints (negative UNVERIFIED, no reference example); OBSERVED */
    public static final TextPattern POINTS = TextPattern.of("sidebar.combat.dojo_points",
            "Points: (?<points>-?\\d{1,9}(?:,\\d{3}){0,2})(?: \\((?<gain>[+-]\\d{1,9}(?:,\\d{3}){0,2})\\)| .*)?",
            "Points: 0",
            "Points: 10 (+10)",
            "Points: 20 (-10)",
            "Points: 1,040",
            "Points: -10");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt dojotime (minutes UNVERIFIED); OBSERVED */
    public static final TextPattern TIME = TextPattern.of("sidebar.combat.dojo_time",
            "Time: (?<time>(?:\\d+m )?\\d+s|\\d+m)(?: \\((?<extra>\\d+s)\\)| .*)?",
            "Time: 20s",
            "Time: 7s (0s)",
            "Time: 1m 30s");

    /** Source: SkyHanni DojoRankDisplay.kt inventoryName; OBSERVED */
    public static final TextPattern MENU = TextPattern.of("menu.combat.dojo_menu",
            "Challenges",
            "Challenges");

    /** Source: SkyHanni DojoRankDisplay.kt inventory.dojo.rankdisplay.name; OBSERVED */
    public static final TextPattern TEST_ITEM = TextPattern.of("menu.combat.dojo_test_item",
            "Test of " + TEST_NAMES + "",
            "Test of Force");

    /** Source: SkyHanni DojoRankDisplay.kt inventory.dojo.rankdisplay.rank; OBSERVED */
    public static final TextPattern RANK = TextPattern.of("menu.combat.dojo_rank",
            "Your Rank: (?<rank>[SABCDF]) \\((?<points>\\d{1,9}(?:,\\d{3}){0,2})\\)",
            "Your Rank: S (1043)",
            "Your Rank: F (0)",
            "Your Rank: B (612)",
            "Your Rank: S (1,043)");

    /** Source: SkyHanni MobFilter.kt filter.dojo (negative UNVERIFIED, no reference example); OBSERVED */
    public static final TextPattern TAG = TextPattern.of("nametag.combat.dojo_points",
            "(?<points>-?\\d{1,9}(?:,\\d{3}){0,2}) pts",
            "10 pts",
            "20 pts",
            "30 pts",
            "-10 pts");

    /** Source: Skyblocker DisciplineTestHelper.java SWORD_TO_NAME_LOOKUP; OBSERVED */
    public static final TextPattern SWORD = TextPattern.of("nametag.combat.dojo_sword",
            UNDEAD + " (?<sword>Wood|Iron|Gold|Diamond)",
            UNDEAD + " Wood",
            UNDEAD + " Iron",
            UNDEAD + " Gold",
            UNDEAD + " Diamond");

    /** Source: no reference; UNVERIFIED */
    public static final TextPattern PROTECTION = TextPattern.anchored("chat.combat.dojo_protection", "Master Tao",
            "(?<enter>Master Tao sees you getting ready to do the Dojo and grants you damage protection\\.|As Master Tao's student, he protects you by preventing all damage in the Dojo\\.)|(?<leave>As you leave the Dojo, Master Tao's protection dissipates\\.|Master Tao sees you getting ready to leave the Dojo and removes your protection\\.)",
            "Master Tao sees you getting ready to do the Dojo and grants you damage protection.",
            "As Master Tao's student, he protects you by preventing all damage in the Dojo.",
            "As you leave the Dojo, Master Tao's protection dissipates.",
            "Master Tao sees you getting ready to leave the Dojo and removes your protection.");

    private DojoPatterns() {}
}
