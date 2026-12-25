package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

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
    /** Source: SkyHanni DungeonChatFilter.kt ("thinks the answer is"); OBSERVED. The other verbs: no reference. */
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
    /** Source: Skyblocker Trivia.java and Odin QuizSolver.kt (final question); OBSERVED. The other wordings: no reference. */
    static final TextPattern DONE = TextPattern.anchored(PREFIX + "done", "Omniscient", NPC
            + "(?i).*(?:I bestow upon you all the power of a hundred years!|all (?:three |3 )?questions.*correctly|(?:answered|completed) all (?:three |3 )?questions"
            + "|passed (?:my|the) (?:quiz|test)|earned (?:the )?blessing of time|answered the final question correctly).*",
            "[STATUE] Oruo the Omniscient: I bestow upon you all the power of a hundred years!",
            "[NPC] Oruo the Omniscient: All three questions answered correctly!",
            "Ouro the Omniscient: You passed my test!",
            "[STATUE] Oruo the Omniscient: Player1 answered the final question correctly!");
    /** Source: Skyblocker Trivia.java and Odin PuzzleSolvers.kt; OBSERVED. The other wordings: no reference. */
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
            "[STATUE] Oruo the Omniscient: 2 questions left... Then you will have proven your worth to me!",
            "[STATUE] Oruo the Omniscient: I am Oruo the Omniscient. I have lived many lives. I have learned all there is to know.");

    /**
     * Questions and answers as Skyblocker Trivia.java and Odin quiz-answers.json have them (both spellings "Spider's
     * Den" and "Spiders Den", Backwater Bayou, the question wrapped after "sells stained"); OBSERVED except Gold Mine,
     * the older counts and the real spiders and dragons in the two "not" questions (no reference; UNVERIFIED).
     */
    static final List<Entry> ENTRIES = List.of(
            boss("watcher", "The Watcher", "Stalker"),
            boss("bonzo", "Bonzo", "New Necromancer"),
            boss("scarf", "Scarf", "Apprentice Necromancer"),
            boss("professor", "The Professor", "Professor"),
            boss("thorn", "Thorn", "Shaman Necromancer"),
            boss("livid", "Livid", "Master Necromancer"),
            boss("sadan", "Sadan", "Necromancer Lord"),
            fixed("wither_lords", "Maxor|Goldor|Storm|Necron", "The Wither Lords",
                    "What is the status of Maxor?", "What is the status of Goldor?", "What is the status of Storm?",
                    "What is the status of Necron?", "What is the status of Maxor, Storm, Goldor, and Necron?"),
            fixed("rick", "brothers?", "Rick",
                    "Which brother is on the Spider's Den?", "Which brother is on the Spiders Den?"),
            fixed("rick_brother", "Rick", "Pat", "What is the name of Rick's brother?"),
            fixed("glass_vendor", "stained glass|stained-glass|sells stained|glass(?=\\?$)", "Wool Weaver",
                    "What is the name of the vendor in the Hub who sells stained", "glass?"),
            fixed("pet_upgrader", "pets?", "Kat", "What is the name of the person that upgrades pets?"),
            fixed("nether_lady", "Nether", "Elle", "What is the name of the lady of the Nether?"),
            fixed("rogue_sword", "Rogue Sword", "Jamie", "Which villager in the Village gives you a Rogue Sword?"),
            count("minions", "unique minions", 61, 69, "", "How many unique minions are there?"),
            count("souls_total", "Fairy Souls (?:are there )?(?:in total|in SkyBlock|overall)|total Fairy Souls|"
                    + "Fairy Souls are there(?=\\s*\\?$)", 273, 295, "", "How many total Fairy Souls are there?"),
            souls("hub", "(?<!Dungeon )Hub", 80, 81, "Hub", "The Hub"),
            souls("spiders_den", "Spider['’]?s Den", 19, 19, "Spider's Den", "Spiders Den"),
            souls("end", "The End", 12, 12, "The End"),
            souls("farming_islands", "Farming Islands", 20, 20, "The Farming Islands"),
            souls("crimson_isle", "Crimson Isle", 29, 29, "Crimson Isle"),
            souls("park", "The Park", 12, 12, "The Park"),
            souls("jerry", "Jerry['’]?s Workshop", 5, 5, "Jerry's Workshop"),
            souls("deep_caverns", "Deep Caverns", 21, 22, "Deep Caverns"),
            souls("gold_mine", "Gold Mine", 12, 12, "Gold Mine"),
            souls("golemforge", "Golemforge", 15, 15, "Golemforge"),
            souls("dungeon_hub", "Dungeon Hub", 7, 7, "Dungeon Hub"),
            souls("backwater_bayou", "Backwater Bayou", 5, 5, "Backwater Bayou"),
            exclude("not_spiders_den", "(?:not|never|doesn['’]t).*Spider['’]?s Den",
                    "Which of these enemies does not spawn in the Spider's Den?",
                    "Which of these enemies does not spawn in the Spiders Den?",
                    " ", "(?:Dasher|Splitter|Weaver|Voracious)(?: Spider)?|Spider Jockey|Silverfish|Gravel Skeleton"
                            + "|(?:Toxic )?Rain Slime|Broodmother|Arachne(?:'s (?:Brood|Keeper))?",
                    "Dasher Spider", "Arachne's Keeper"),
            exclude("not_end_dragon", "End Dragon|dragon.*End|not a dragon|not.*dragon",
                    "Which of these is not a dragon in The End?", "is not a dragon in The End?",
                    "Dragon", "(?:Protector|Old|Wise|Unstable|Young|Strong|Superior) Dragon", "Wise Dragon", "Old Dragon"),
            new Entry("night_only", Kind.FIXED, question("night_only", "at night|during (?:the )?night(?:time)?",
                    "Which of these monsters only spawns at night?"),
                    answer("night_only", " ", "Zombie Villager|Ghast", "Zombie Villager", "Ghast")),
            new Entry("year", Kind.YEAR, question("year", "year", "What SkyBlock year is it?"), null));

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
        return fixed(slug, name.replace("The ", ""), answer, "What is the status of " + name + "?");
    }

    private static TextPattern question(String slug, String phrase, String... examples) {
        String guard = switch (slug) {
            case "rick" -> "(?!.*\\bRick\\b)";
            case "souls_hub" -> "(?!.*(?:glass|stained))";
            case "souls_spiders_den" -> "(?!.*(?:brother|not|never|doesn['’]t))";
            case "souls_end" -> "(?!.*dragon)";
            default -> "";
        };
        return TextPattern.of(PREFIX + "q_" + slug, "(?i)(?!.*[:ⓐⓑⓒ])" + guard + ".*\\b(?:" + phrase + ")\\b.*",
                Stream.of(examples).map(line -> "    " + line).toArray(String[]::new));
    }

    private static Entry fixed(String slug, String phrase, String answer, String... questions) {
        return new Entry(slug, Kind.FIXED, question(slug, phrase, questions),
                answer(slug, answer, answer, answer, answer));
    }

    private static Entry exclude(String slug, String phrase, String first, String second,
                                 String anchor, String members, String a, String b) {
        return new Entry(slug, Kind.EXCLUDE, question(slug, phrase, first, second),
                answer(slug, anchor, members, a, b));
    }

    private static Entry souls(String slug, String phrase, int old, int current, String... places) {
        return count("souls_" + slug, phrase, old, current, places[0], Stream.of(places)
                .map(place -> "How many Fairy Souls are there in " + place + "?").toArray(String[]::new));
    }

    private static Entry count(String slug, String phrase, int old, int current, String place, String... questions) {
        String unit = slug.equals("minions") ? " Minions" : " Fairy Souls";
        String numbers = old == current ? "" + old : "(?:" + old + "|" + current + ")";
        // A bare 12 legitimately matches three keys (and a bare 5 two). Include the island in those example lines
        // so an override can be validated independently. Actual bare matches use the active slug.
        String suffix = old == 12 || old == 5 ? " in " + place : "";
        return new Entry(slug, Kind.FIXED, question(slug, phrase, questions),
                answer(slug, Integer.toString(old).substring(0, 1), numbers + "(?:" + unit + ")?"
                        + (suffix.isEmpty() ? "" : "(?:" + suffix + ")?"), old + suffix, current + unit + suffix));
    }

    private static TextPattern answer(String slug, String anchor, String body, String first, String second) {
        return TextPattern.anchored(PREFIX + "a_" + slug, anchor, OPTION_START + "(?:" + body + ")\\s*",
                "  ⓐ " + first, "    ⓒ " + second);
    }

    private QuizData() {}
}
