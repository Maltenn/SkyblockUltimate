package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.WeirdoPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class DungeonPatternTest {
    @TestFactory
    Stream<DynamicTest> examples() {
        var patterns = new ArrayList<>(List.of(
                SecretTracker.FOUND, SecretTracker.NONE, SecretChime.LOCKED, SecretChime.USED, SecretChime.OPENED, SecretSignals.POTION,
                BlazeOrder.PUZZLE, BlazeRoster.NAME, BloodPatterns.SUMMON, BloodPatterns.MOVE,
                BloodPatterns.FAILED, BloodPatterns.WATCHER, BoulderPatterns.PUZZLE, CluePatterns.ALSO,
                CluePatterns.NAME, CluePatterns.CLUE, CluePatterns.WEIRDOS, CluePatterns.TIC, CluePatterns.QUIZ,
                CluePatterns.LOST, CluePatterns.BLAZE, CluePatterns.PET, CluePatterns.PAGE,
                ColorPatterns.SELECT, ColorPatterns.SAME, CroesusLore.MASTER, CroesusLore.UNOPENED, CroesusLore.KISMET,
                PartyFinderPatterns.LEVELS, PartyFinderPatterns.OWN_LEVEL, PartyFinderPatterns.PREVIOUS,
                ProgressPatterns.SKILL, ProgressPatterns.MASTERY, ProgressPatterns.XP, ProgressPatterns.CONVERT,
                CroesusLore.OPENED, CroesusLore.DONE, CroesusLore.FLOOR, CroesusLore.TIER, CroesusLore.EXPIRY,
                CroesusLore.UNIT, CroesusLore.CONTENTS, CroesusLore.COST, CroesusLore.FREE, CroesusLore.DROP,
                CroesusLore.ESSENCE, CroesusLore.COMPLETED, DoorPatterns.WITHER_DOOR_OPEN, DoorPatterns.KEYS, DungeonCallouts.KEY_OBTAINED,
                DungeonCallouts.KEY_PICKED, DungeonCallouts.BLOOD_SPAWNED, DungeonCallouts.BLOOD_DONE,
                DungeonCallouts.PUZZLE_FAIL, DungeonCallouts.DEATH, DungeonSpecial.PRINCE_LINE,
                DungeonSpecial.BAT_LINE, DungeonSpecial.MIMIC_LINE, DungeonSpecial.PARTY, DungeonSpecial.NAME,
                DungeonStats.TEAM_SCORE, DungeonText.FLOOR, DungeonText.TIME, DungeonText.CLEARED,
                DungeonText.SECRETS_PCT, DungeonText.SECRETS, DungeonText.CRYPTS, DungeonText.DEATHS,
                DungeonText.ROOMS, DungeonText.PUZZLE, IcePatterns.PUZZLE, WaterPatterns.PUZZLE, LeapPatterns.TITLE,
                LeapPatterns.UNAVAILABLE, LeapPatterns.TEAMMATE, LeapPatterns.LEAPED, LeapRoster.COLOR,
                LeapRoster.TOKEN, LividPatterns.TAG, LividPatterns.BODY, LividPatterns.FOUND, LividPatterns.WRONG,
                LividPatterns.INTRO, MobKinds.STARRED, MobKinds.MINIBOSS, MobKinds.FEL, OrderPatterns.TITLE,
                PanesPatterns.TITLE, PartyRoster.SIZE, PartyRoster.MEMBER, PersonalSecrets.SUMMARY,
                PersonalSecrets.SEARCHED, PersonalSecrets.BAT, QuizYear.YEAR, SaverPatterns.BONZO,
                SaverPatterns.SPIRIT, SaverPatterns.PHOENIX, SaverPatterns.COOLDOWN, SimonPatterns.PROGRESS,
                BossDeathCues.DEATH, SplitCues.START, SplitCues.OPEN, SplitCues.ENTRY, SplitCues.END, SplitCues.BONZO.cue(),
                KuudraCues.STUN, SplitCues.SCARF.cue(), SplitCues.GUARDIANS.cue(), SplitCues.PROFESSOR.cue(),
                SplitCues.TERRACOTTAS.cue(), SplitCues.GIANTS.cue(), SplitCues.MAXOR.cue(),
                SplitCues.STORM.cue(), SplitCues.TERMS.cue(), SplitCues.GOLDOR.cue(), SplitCues.NECRON.cue(),
                WayBack.FAIRY, TeamPatterns.TEAMMATE, TeamPatterns.REVIVED, TeamPatterns.ULT, TeamPatterns.STONES,
                TerminalMenu.PREFIX, TickPatterns.STORM_DEFEATED, TickPatterns.STORM_CHARGE, TickPatterns.STORM_CRUSHED, TickPatterns.NECRON_INTRO, TickPatterns.NECRON_DROP,
                DragonPatterns.ADMITTED, RelicSpots.PICKED, WeirdoLines.JOIN,
                WeirdoPatterns.NPC, WeirdoPatterns.SOLVED, WeirdoPatterns.FAILED));
        for (var clause : WeirdoPatterns.values()) patterns.add(clause.pattern());
        patterns.addAll(QuizData.ALL);
        patterns.addAll(ChestProfitPatterns.ALL);
        patterns.addAll(GoldorPatterns.ALL);
        patterns.addAll(CrystalPatterns.ALL);
        patterns.add(MelodyCalls.CALL);
        patterns.addAll(DevicePatterns.ALL);
        patterns.addAll(MilestonePatterns.ALL);
        patterns.addAll(BossGuidePatterns.ALL);
        return patterns.stream().map(p -> DynamicTest.dynamicTest(p.key().value(), () -> {
            for (String example : p.examples()) {
                assertTrue(p.compiled().matcher(example).matches(), example);
                p.anchor().ifPresent(anchor -> assertTrue(example.contains(anchor)));
            }
        }));
    }

    /** Full server lines from Skyblocker DungeonSplitsWidget.java and Odin ExtraStats.kt (rule 14). */
    @Test
    void referenceSplitAndSummaryLines() {
        record Case(TextPattern pattern, String line) {}
        for (var entry : List.of(
                new Case(SplitCues.OPEN, "[BOSS] The Watcher: Congratulations, you made it through the Entrance."),
                new Case(SplitCues.OPEN, "[BOSS] The Watcher: So you made it this far... interesting."),
                new Case(SplitCues.OPEN, "[BOSS] The Watcher: You've managed to scratch and claw your way here, eh?"),
                new Case(SplitCues.OPEN, "[BOSS] The Watcher: I'm starting to get tired of seeing you around here..."),
                new Case(SplitCues.OPEN, "[BOSS] The Watcher: Oh.. hello?"),
                new Case(SplitCues.OPEN, "[BOSS] The Watcher: Things feel a little more roomy now, eh?"),
                new Case(SplitCues.ENTRY, "[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable."),
                new Case(SplitCues.ENTRY, "[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!"),
                new Case(SplitCues.ENTRY, "[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows."),
                new Case(SplitCues.ENTRY, "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!"),
                new Case(SplitCues.END, "                        ☠ Defeated Maxor, Storm, Goldor, and Necron in 05m 41s"),
                new Case(DungeonStats.TEAM_SCORE, "                         Team Score: 305 (S+) (NEW RECORD!)"),
                new Case(PersonalSecrets.SUMMARY, "                         Secrets Found: 21"))) {
            assertTrue(entry.pattern().compiled().matcher(entry.line()).matches(), entry.line());
        }
    }

    @Test
    void deathMessages() {
        for (String line : List.of(
                " ☠ Someone disconnected from the Dungeon and became a ghost.",
                " ☠ You were killed by Someone and became a ghost.",
                " ☠ You were crushed and became a ghost.",
                " ☠ You suffocated and became a ghost.",
                " ☠ You fell into a deep hole and became a ghost.",
                " ☠ You died to a trap and became a ghost.",
                " ☠ You died to a mob and became a ghost.",
                " ☠ You died and became a ghost.",
                " ☠ You burnt to death and became a ghost.",
                " ☠ Someone was killed by Someone and became a ghost.",
                " ☠ Someone was crushed and became a ghost.",
                " ☠ Someone suffocated and became a ghost.",
                " ☠ Someone fell to their death with help from Someone and became a ghost.",
                " ☠ Someone fell into a deep hole and became a ghost.",
                " ☠ Someone died to a trap and became a ghost.",
                " ☠ Someone died to a mob and became a ghost.",
                " ☠ Someone died and became a ghost.",
                " ☠ Someone burnt to death and became a ghost.")) {
            assertTrue(DungeonCallouts.DEATH.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void bossMessages() {
        for (String line : List.of(
                "[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.",
                "[BOSS] Scarf: This is where the journey ends for you, Adventurers.",
                "[BOSS] The Professor: I was burdened with terrible news recently...",
                "[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!",
                "[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.",
                "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!",
                "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!")) {
            assertTrue(SplitCues.ENTRY.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void watcherGreetings() {
        for (String line : List.of(
                "[BOSS] The Watcher: Congratulations, you made it through the Entrance.",
                "[BOSS] The Watcher: Ah, you've finally arrived.",
                "[BOSS] The Watcher: Ah, we meet again...",
                "[BOSS] The Watcher: So you made it this far... interesting.",
                "[BOSS] The Watcher: You've managed to scratch and claw your way here, eh?",
                "[BOSS] The Watcher: I'm starting to get tired of seeing you around here...",
                "[BOSS] The Watcher: Oh.. hello?",
                "[BOSS] The Watcher: Things feel a little more roomy now, eh?")) {
            assertTrue(SplitCues.OPEN.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void triviaQuestions() {
        for (String line : List.of(
                "What is the status of The Watcher?",
                "What is the status of Bonzo?",
                "What is the status of Scarf?",
                "What is the status of The Professor?",
                "What is the status of Thorn?",
                "What is the status of Livid?",
                "What is the status of Sadan?",
                "What is the status of Maxor?",
                "What is the status of Goldor?",
                "What is the status of Storm?",
                "What is the status of Necron?",
                "What is the status of Maxor, Storm, Goldor, and Necron?",
                "Which brother is on the Spider's Den?",
                "What is the name of Rick's brother?",
                "glass?",
                "What is the name of the person that upgrades pets?",
                "What is the name of the lady of the Nether?",
                "Which villager in the Village gives you a Rogue Sword?",
                "How many unique minions are there?",
                "Which of these enemies does not spawn in the Spider's Den?",
                "Which of these monsters only spawns at night?",
                "Which of these is not a dragon in The End?",
                "How many total Fairy Souls are there?",
                "How many Fairy Souls are there in Spider's Den?",
                "How many Fairy Souls are there in The End?",
                "How many Fairy Souls are there in The Farming Islands?",
                "How many Fairy Souls are there in Crimson Isle?",
                "How many Fairy Souls are there in The Park?",
                "How many Fairy Souls are there in Jerry's Workshop?",
                "How many Fairy Souls are there in Hub?",
                "How many Fairy Souls are there in The Hub?",
                "How many Fairy Souls are there in Deep Caverns?",
                "How many Fairy Souls are there in Golemforge?",
                "How many Fairy Souls are there in Dungeon Hub?",
                "What SkyBlock year is it?")) {
            assertEquals(1, QuizData.ENTRIES.stream()
                    .filter(e -> e.question().compiled().matcher("    " + line).matches()).count(), line);
        }
    }

    @Test
    void referenceAnswers() {
        accepts("minions", "69 Minions");
        accepts("night_only", "Ghast", "Zombie Villager");
        accepts("not_spiders_den", "Zombie Spider", "Cave Spider", "Wither Skeleton", "Dashing Spooder",
                "Broodfather", "Night Spider");
        accepts("not_end_dragon", "Zoomer Dragon", "Weak Dragon", "Stonk Dragon", "Holy Dragon", "Boomer Dragon",
                "Booger Dragon", "Older Dragon", "Elder Dragon", "Stable Dragon", "Professor Dragon");
    }

    private static void accepts(String slug, String... options) {
        var entry = QuizData.ENTRIES.stream().filter(e -> e.slug().equals(slug)).findFirst().orElseThrow();
        for (String option : options) {
            boolean matched = entry.answer().compiled().matcher("     ⓐ " + option).matches();
            assertEquals(entry.kind() != QuizData.Kind.EXCLUDE, matched, option);
        }
    }

    @Test
    void statueAndChoices() {
        String prefix = "[STATUE] Oruo the Omniscient: ";
        for (String line : List.of(
                "[STATUE] Oruo the Omniscient: Though I sit stationary in this prison that is The Catacombs, my knowledge knows no bounds.",
                "[STATUE] Oruo the Omniscient: Prove your knowledge by answering 3 questions and I shall reward you in ways that transcend time!",
                "[STATUE] Oruo the Omniscient: Answer incorrectly, and your moment of ineptitude will live on for generations.",
                "[STATUE] Oruo the Omniscient: 2 questions left... Then you will have proven your worth to me!",
                "[STATUE] Oruo the Omniscient: One more question!",
                "[STATUE] Oruo the Omniscient: I bestow upon you all the power of a hundred years!",
                "[STATUE] Oruo the Omniscient: You've already proven enough to me! No need to press more of my buttons!",
                "[STATUE] Oruo the Omniscient: I've had enough of you and your party fiddling with my buttons. Scram!",
                "[STATUE] Oruo the Omniscient: Enough! My buttons are not to be pressed with such lack of grace!")) {
            assertTrue(QuizData.STATUE.compiled().matcher(line).matches());
            assertFalse(QuizData.FAILED.compiled().matcher(line).matches());
        }
        for (var p : List.of(QuizData.CORRECT, QuizData.DONE, QuizData.FAILED)) {
            assertTrue(p.examples().stream().anyMatch(s -> s.startsWith(prefix)
                    && QuizData.STATUE.compiled().matcher(s).matches()));
        }
        for (String option : List.of("     ⓐ Answer 1", "     ⓑ Answer 2", "     ⓒ Answer 3")) {
            assertTrue(QuizData.OPTION.compiled().matcher(option).matches());
        }
    }

    @Test
    void referenceClues() {
        assertTrue(WeirdoPatterns.SOLVED.compiled().matcher(
                "PUZZLE SOLVED! Alex wasn't fooled by Baxter! Good job!").matches());
        var parser = new WeirdoLines(TextPattern::compiled);
        for (String clue : List.of(
                "[NPC] Baxter: My chest doesn't have the reward. We are all telling the truth.",
                "[NPC] Hope: The reward isn't in any of our chests.",
                "[NPC] Hope: The reward is not in my chest!",
                "[NPC] Baxter: My chest has the reward and I'm telling the truth!",
                "[NPC] Hope: At least one of them is lying, and the reward is not in Baxter's chest!",
                "[NPC] Hope: Both of them are telling the truth. Also, Baxter has the reward in their chest!")) {
            var npc = WeirdoPatterns.NPC.compiled().matcher(clue);
            assertTrue(npc.matches());
            assertTrue(parser.parse(npc.group("text")).isPresent(), clue);
        }
    }

    @Test
    void sidebarAndTabValues() {
        assertEquals(77, DungeonText.seconds(List.of("Time Elapsed: 01m 17s")).orElseThrow());
        assertEquals(99.5, DungeonText.percent(List.of("Cleared: 99,5% (300)"), DungeonText.CLEARED).orElseThrow());
        assertEquals(new DungeonText.Puzzles(1, 0, 1),
                DungeonText.puzzles(List.of("Tic-Tac-Toe: [✔] (Alex)", "???: [✦]")));
        var row = LeapPatterns.TEAMMATE.compiled().matcher("[393] [YOUTUBE] Remittal Σ♲ (Mage XL)");
        assertTrue(row.matches());
        assertEquals("Remittal", row.group("name"));
        assertEquals("XL", row.group("level"));
        assertFalse(DungeonCallouts.DEATH.compiled().matcher(" ☠ Defeated Bonzo").matches());
    }
}
