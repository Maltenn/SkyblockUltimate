package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;

/** Match fragments independently on wrapped questions. */
final class QuizData {
    enum Kind { FIXED, EXCLUDE, YEAR }

    record Entry(String slug, Kind kind, TextPattern question, TextPattern answer) {
        /** Counts change when Hypixel adds something. Names have stayed the same. */
        boolean counts() {
            return slug.equals("minions") || slug.startsWith("souls_");
        }
    }

    private static final String PREFIX = "chat.dungeon.quiz.";
    private static final String NPC = "\\s*(?:\\[(?:NPC|STATUE)] )?(?:Oruo|Ouro) the Omniscient:\\s*";
    private static final String OPTION_START = "\\s*[ⓐⓑⓒ]\\s+";
    /** Source: Skyblocker Trivia.java; OBSERVED */
    static final TextPattern OPTION = TextPattern.of(PREFIX + "option",
            "\\s*(?<letter>[ⓐⓑⓒ])\\s+(?<text>\\S.*?)\\s*", "  ⓑ Rick", "    ⓐ 80 Fairy Souls",
            "     ⓐ Answer 1", "     ⓑ Answer 2", "     ⓒ Answer 3");
    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    static final TextPattern VOTE = TextPattern.anchored(PREFIX + "vote", "Omniscient", NPC
            + "(?:\\[[^]]+] )?(?<player>\\w{1,16}) (?:has )?(?:thinks the answer is|picked|selected|chose|chosen|answered|voted for)"
            + "[: ]+['\"]?(?<letter>[ⓐⓑⓒ])\\s+(?<text>[^!?.'\",]+(?:'s [\\w ]+)?).*",
            "[STATUE] Oruo the Omniscient: Alex thinks the answer is  ⓑ Rick! Lock in your party's answer in my Chamber!",
            "[NPC] Oruo the Omniscient: Player2 picked ⓐ Pat! Press the button to confirm.",
            "Ouro the Omniscient: Moss_3 has selected ⓒ New Necromancer.");
    /** Source: Skyblocker Trivia.java; OBSERVED */
    static final TextPattern CORRECT = TextPattern.anchored(PREFIX + "correct", "Omniscient", NPC
            + "(?i)(?=.*\\bcorrect(?:ly)?\\b).*question #?(?<number>[123])\\b.*",
            "[STATUE] Oruo the Omniscient: Player answered Question #2 correctly!",
            "Ouro the Omniscient: Question 1 was answered correctly!",
            "[NPC] Oruo the Omniscient: You answered question #2 correctly.");
    /** Source: Skyblocker Trivia.java; OBSERVED */
    static final TextPattern DONE = TextPattern.anchored(PREFIX + "done", "Omniscient", NPC
            + "(?i).*(?:I bestow upon you all the power of a hundred years!|all (?:three |3 )?questions.*correctly|(?:answered|completed) all (?:three |3 )?questions"
            + "|passed (?:my|the) (?:quiz|test)|earned (?:the )?blessing of time|answered the final question correctly).*",
            "[STATUE] Oruo the Omniscient: I bestow upon you all the power of a hundred years!",
            "[NPC] Oruo the Omniscient: All three questions answered correctly!",
            "Ouro the Omniscient: You passed my test!",
            "[STATUE] Oruo the Omniscient: Player1 answered the final question correctly!");
    /** Source: Skyblocker Trivia.java; OBSERVED */
    static final TextPattern FAILED = TextPattern.anchored(PREFIX + "failed", "Omniscient", NPC
            + "(?i)(?!\\s*Answer incorrectly,).*\\b(?:Yikes|wrong|incorrect(?:ly)?|failed)\\b.*",
            "[STATUE] Oruo the Omniscient: Yikes",
            "Oruo the Omniscient: You failed my test!", "[NPC] Ouro the Omniscient: Incorrect answer!",
            "[STATUE] Oruo the Omniscient: Player1 chose the wrong answer! I shall never forget this moment of misrememberance.");
    /** The first question comes 11 seconds after this. Source: Odin QuizSolver.kt; OBSERVED */
    static final TextPattern START = TextPattern.anchored(PREFIX + "start", "Omniscient", NPC
            + "I am Oruo the Omniscient\\. I have lived many lives\\. I have learned all there is to know\\.",
            "[STATUE] Oruo the Omniscient: I am Oruo the Omniscient. I have lived many lives. I have learned all there is to know.",
            "Oruo the Omniscient: I am Oruo the Omniscient. I have lived many lives. I have learned all there is to know.");
    /** The next question comes 5 seconds after this. Source: Odin QuizSolver.kt; OBSERVED */
    static final TextPattern MORE = TextPattern.anchored(PREFIX + "more", "Omniscient", NPC
            + "(?:2 questions left\\.\\.\\. Then you will have proven your worth to me!|One more question!)",
            "[STATUE] Oruo the Omniscient: 2 questions left... Then you will have proven your worth to me!",
            "[STATUE] Oruo the Omniscient: One more question!");
    /** Source: Skyblocker Trivia.java; OBSERVED */
    static final TextPattern STATUE = TextPattern.anchored(PREFIX + "statue", "Omniscient", NPC + ".*",
            "[STATUE] Oruo the Omniscient: One more question!",
            "Ouro the Omniscient: Welcome, adventurers!", "[NPC] Oruo the Omniscient: Are you ready?");

    /**
     * Source: Skyblocker Trivia.java, Odin quiz-answers.json and QuizSolver.kt (both spellings "Spider's Den" and
     * "Spiders Den", Backwater Bayou, the question wrapped after "sells stained"); OBSERVED except Gold Mine
     * (Source: no reference; UNVERIFIED).
     */
    static final List<Entry> ENTRIES = List.of(
            boss("watcher", "The Watcher", "Stalker"),
            boss("bonzo", "Bonzo", "New Necromancer"),
            boss("scarf", "Scarf", "Apprentice Necromancer"),
            boss("professor", "The Professor", "Professor"),
            boss("thorn", "Thorn", "Shaman Necromancer"),
            boss("livid", "Livid", "Master Necromancer"),
            boss("sadan", "Sadan", "Necromancer Lord"),
            fixed("wither_lords", "Maxor|Goldor|Storm|Necron",
                    "What is the status of Goldor?", "What status do Maxor, Storm, Goldor and Necron share?",
                    "The Wither Lords"),
            fixed("rick", "brothers?",
                    "Which brother lives in the Spider's Den?", "Which of the two brothers is in the Spider's Den?", "Rick"),
            fixed("rick_brother", "Rick", "What is Rick's brother called?", "Who is the brother of Rick?", "Pat"),
            fixed("glass_vendor", "stained glass|stained-glass|sells stained|glass(?=\\?$)",
                    "Who sells stained glass in the Hub?", "Name the stained-glass merchant.", "Wool Weaver"),
            fixed("pet_upgrader", "pets?", "Who upgrades pets?", "Who can raise a pet's rarity?", "Kat"),
            fixed("nether_lady", "Nether", "Who is the lady of the Nether?", "Name the Nether lady.", "Elle"),
            fixed("rogue_sword", "Rogue Sword", "Who gives you a Rogue Sword?", "Which villager offers the Rogue Sword?", "Jamie"),
            count("minions", "unique minions", "How many unique minions exist?", "Count the unique minions.", 61, 69, ""),
            count("souls_total", "Fairy Souls (?:are there )?(?:in total|in SkyBlock|overall)|total Fairy Souls|"
                    + "Fairy Souls are there(?=\\s*\\?$)",
                    "How many Fairy Souls are there in total?", "How many Fairy Souls in SkyBlock?", 273, 295, ""),
            souls("hub", "(?<!Dungeon )Hub", "Hub", 80, 81),
            souls("spiders_den", "Spider['’]?s Den", "Spider's Den", 19, 19),
            souls("end", "The End", "The End", 12, 12),
            souls("farming_islands", "Farming Islands", "Farming Islands", 20, 20),
            souls("crimson_isle", "Crimson Isle", "Crimson Isle", 29, 29),
            souls("park", "The Park", "The Park", 12, 12),
            souls("jerry", "Jerry['’]?s Workshop", "Jerry's Workshop", 5, 5),
            souls("deep_caverns", "Deep Caverns", "Deep Caverns", 21, 22),
            souls("gold_mine", "Gold Mine", "Gold Mine", 12, 12),
            souls("golemforge", "Golemforge", "Golemforge", 15, 15),
            souls("dungeon_hub", "Dungeon Hub", "Dungeon Hub", 7, 7),
            souls("backwater_bayou", "Backwater Bayou", "Backwater Bayou", 5, 5),
            exclude("not_spiders_den", "(?:not|never|doesn['’]t).*Spider['’]?s Den",
                    "Which mob is not found in the Spider's Den?", "Which never appears in Spider's Den?",
                    " ", "(?:Dasher|Splitter|Weaver|Voracious)(?: Spider)?|Spider Jockey|Silverfish|Gravel Skeleton"
                            + "|(?:Toxic )?Rain Slime|Broodmother|Arachne(?:'s (?:Brood|Keeper))?",
                    "Dasher Spider", "Arachne's Keeper"),
            exclude("not_end_dragon", "End Dragon|dragon.*End|not a dragon|not.*dragon",
                    "Which is not an End Dragon?", "Which dragon does not live in The End?",
                    "Dragon", "(?:Protector|Old|Wise|Unstable|Young|Strong|Superior) Dragon", "Wise Dragon", "Old Dragon"),
            new Entry("night_only", Kind.FIXED, question("night_only", "at night|during (?:the )?night(?:time)?", "Which only spawns at night?",
                    "Which mob only appears during the night?"),
                    answer("night_only", " ", "Zombie Villager|Ghast", "Zombie Villager", "Ghast")),
            new Entry("year", Kind.YEAR, question("year", "year", "What SkyBlock year is it?",
                    "What year are we in?"), null));

    static final List<TextPattern> ALL = patterns();

    private static List<TextPattern> patterns() {
        var all = new ArrayList<>(List.of(OPTION, VOTE, CORRECT, DONE, FAILED, START, MORE, STATUE));
        for (Entry entry : ENTRIES) {
            all.add(entry.question());
            if (entry.answer() != null) all.add(entry.answer());
        }
        return List.copyOf(all);
    }

    private static Entry boss(String slug, String name, String answer) {
        return fixed(slug, name.replace("The ", ""), "What is the status of " + name + "?",
                "Which title belongs to " + name + "?", answer);
    }

    private static TextPattern question(String slug, String phrase, String first, String second) {
        String guard = switch (slug) {
            case "rick" -> "(?!.*\\bRick\\b)";
            case "souls_hub" -> "(?!.*(?:glass|stained))";
            case "souls_spiders_den" -> "(?!.*(?:brother|not|never|doesn['’]t))";
            case "souls_end" -> "(?!.*dragon)";
            default -> "";
        };
        return TextPattern.of(PREFIX + "q_" + slug, "(?i)(?!.*[:ⓐⓑⓒ])" + guard + ".*\\b(?:" + phrase + ")\\b.*",
                "    " + first, "  " + second);
    }

    private static Entry fixed(String slug, String phrase, String first, String second, String answer) {
        return new Entry(slug, Kind.FIXED, question(slug, phrase, first, second),
                answer(slug, answer, answer, answer, answer));
    }

    private static Entry exclude(String slug, String phrase, String first, String second,
                                 String anchor, String members, String a, String b) {
        return new Entry(slug, Kind.EXCLUDE, question(slug, phrase, first, second),
                answer(slug, anchor, members, a, b));
    }

    private static Entry souls(String slug, String phrase, String place, int old, int current) {
        return count("souls_" + slug, phrase,
                "How many Fairy Souls are on " + place + "?", "Count the Fairy Souls around " + place + ".",
                old, current, place);
    }

    private static Entry count(String slug, String phrase, String first, String second, int old, int current, String place) {
        String unit = slug.equals("minions") ? " Minions" : " Fairy Souls";
        String numbers = old == current ? "" + old : "(?:" + old + "|" + current + ")";
        // A bare 12 legitimately matches three keys (and a bare 5 two). Include the island in those example lines
        // so an override can be validated independently. Actual bare matches use the active slug.
        String suffix = old == 12 || old == 5 ? " in " + place : "";
        return new Entry(slug, Kind.FIXED, question(slug, phrase, first, second),
                answer(slug, Integer.toString(old).substring(0, 1), numbers + "(?:" + unit + ")?"
                        + (suffix.isEmpty() ? "" : "(?:" + suffix + ")?"), old + suffix, current + unit + suffix));
    }

    private static TextPattern answer(String slug, String anchor, String body, String first, String second) {
        return TextPattern.anchored(PREFIX + "a_" + slug, anchor, OPTION_START + "(?:" + body + ")\\s*",
                "  ⓐ " + first, "    ⓒ " + second);
    }

    private QuizData() {}
}
