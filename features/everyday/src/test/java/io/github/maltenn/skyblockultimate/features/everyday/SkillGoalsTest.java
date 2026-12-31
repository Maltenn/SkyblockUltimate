package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SkillGoalsTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> reached = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "garden", "Apple", APPLE);
        values = game.session().values();
        game.services().triggers().listen(Id.of("skill.goal_reached"), reached::add);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private String run(String input) {
        var reply = game.services().modCommands().run("skill " + input);
        assertTrue(reply.done(), input + ": " + reply.text());
        return reply.text();
    }

    private String refuse(String input) {
        var reply = game.services().modCommands().run("skill " + input);
        assertFalse(reply.done(), input);
        return reply.text();
    }

    private void menu(String name, String... lore) {
        var menu = new Menu("your_skills", "Your Skills", Optional.empty(), 54,
                List.of(new MenuItem(20, "golden_hoe", Optional.empty(), 1, name, List.of(lore))));
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
    }

    private void bar(String skill) { // the real action bar, as Hypixel sends it
        game.accept(new Facts.Chat(GameText.of("5,580/5,205     " + skill + "     747/747"), true));
    }

    private void wait(int seconds) { now = now.plusSeconds(seconds); }
    private SkillBook book() { return new SkillBook(game.kernel().services().get(Trackers.class).tracker(Id.of("skill_levels"))); }

    @Test void theLiveMenuGivesExactTotals() throws Exception {
        var recording = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        // Later the recording changes the profile; this is the first time Your Skills opens.
        game.play(new Recording(recording.facts().stream().filter(t -> t.tick() == 3350).toList()));
        assertEquals(54, book().level("Farming"));
        assertEquals(SkillLevels.total(54) + 3_511_280.1, book().xp("Farming"), 0.2);
        assertEquals(404_771_230.7, book().xp("Foraging"), 0.1);
        assertTrue(book().max("Foraging"));
        assertTrue(book().locked("Taming"), "XP for the next level is there, the cap is not raised");
        assertFalse(book().locked("Farming"));
    }

    @Test void aGoalCountsDownAndTellsOnce() {
        assertTrue(refuse("farming 20").contains("/skills"));
        menu("Farming XIX", "Progress to Level XX: 10%", "20,000/200k");
        assertTrue(refuse("farming 19").contains("already"));
        assertTrue(refuse("cooking 20").startsWith("No skill called \"cooking\""));
        refuse("farming twenty");
        refuse("farming 900");
        assertEquals("Farming 20: 180k XP left", run("farming 20"));
        assertEquals("Farming 20 (180k XP left)", run(""));

        bar("+1,000 Farming (21,000/200,000)");
        wait(30);
        bar("+1,000 Farming (22,000/200,000)");
        assertEquals(20L, values.get(SkillTracker.GOAL).orElseThrow());
        assertEquals(178_000L, values.get(SkillTracker.GOAL_XP).orElseThrow());
        assertEquals(178L, values.get(SkillTracker.GOAL_ACTIONS).orElseThrow());
        assertEquals(2_670L, values.get(SkillTracker.GOAL_SECONDS).orElseThrow());
        assertEquals(List.of(), reached);

        game.forgetWhatWasSaid();
        bar("+178,000 Farming (0/300,000)");
        assertEquals(List.of(Map.of("skill", "Farming", "level", 20)), reached);
        assertTrue(values.get(SkillTracker.GOAL).isEmpty());
        game.warp("mini2", "hub", "Apple", APPLE);
        bar("+10 Farming (10/300,000)");
        menu("Farming XX", "Progress to Level XXI: 0%", "10/300k");
        assertEquals(1, reached.size(), "told once, also after a warp");
    }

    @Test void aLevelThatCanBeBoughtOpensItsPage() {
        var opened = new ArrayList<String>();
        try (var published = values.publish(LevelBuyer.BUYER)) {
            published.set(new LevelBuyer() {
                @Override public int highest(String skill) { return skill.equals("Alchemy") ? 50 : 0; }

                @Override public boolean open(String skill, int level, java.util.function.Supplier<OptionalDouble> xp) {
                    return opened.add(skill + " " + level + " from " + xp.get().orElse(-1));
                }
            });
            assertEquals("", run("alchemy 50"));
            assertEquals("", run("alchemy"));
            assertTrue(run("").startsWith("Set a goal"), "nothing to count down yet");
            menu("Alchemy XIX", "Progress to Level XX: 10%", "20,000/200k");
            double xp = SkillLevels.total(19) + 20_000;
            assertEquals("", run("alchemy 30"));
            assertEquals("", run("alchemy"));
            assertTrue(refuse("alchemy 19").contains("already"));
            assertTrue(run("alchemy 60").startsWith("Alchemy 60: "), "past the maximum is a goal only");
            assertEquals("", run("alchemy"));
            assertEquals(List.of("Alchemy 50 from -1.0", "Alchemy 50 from -1.0", "Alchemy 30 from " + xp, "Alchemy 30 from " + xp,
                    "Alchemy 50 from " + xp), opened);
            assertTrue(refuse("farming").startsWith("Say which level"));
        }
        assertTrue(run("alchemy 40").startsWith("Alchemy 40: "), "without the page it is the goal it always was");
    }

    @Test void breaksOtherSkillsAndWarpsDoNotSlowTheRate() {
        bar("+100 Mining (100/50,000)");
        wait(60);
        bar("+100 Mining (200/50,000)");
        long rate = values.get(SkillTracker.PER_HOUR).orElseThrow();
        assertEquals(12_000, rate);
        wait(60);
        game.warp("mini2", "hub", "Apple", APPLE);
        bar("+100 Mining (300/50,000)");
        assertEquals(9_000, values.get(SkillTracker.PER_HOUR).orElseThrow());
        wait(3_600);
        bar("+5 Combat (5/50,000)");
        wait(3_600);
        bar("+100 Mining (400/50,000)");
        assertEquals(12_000, values.get(SkillTracker.PER_HOUR).orElseThrow(), "only the two minutes of mining count");
    }

    @Test void goalsStayWithTheirProfile() {
        menu("Mining XIX", "Progress to Level XX: 10%", "20,000/200k");
        run("mining 25");
        game.warp("mini2", "hub", "Pear", PEAR);
        assertTrue(run("").startsWith("Set a goal"));
        game.warp("mini3", "hub", "Apple", APPLE);
        assertTrue(run("").startsWith("Mining 25"));
        run("mining off");
        assertTrue(run("").startsWith("Set a goal"));
    }

    @Test void percentagesFollowOurOwnSum() {
        menu("Mining XIX", "Progress to Level XX: 10%", "20,000/200k");
        bar("+50.5 Mining (10.03%)");
        assertEquals(SkillLevels.total(19) + 20_050.5, book().xp("Mining"), 1e-6);
        bar("+10 Mining (50.00%)"); // XP came in elsewhere
        assertEquals(SkillLevels.total(19) + 100_000, book().xp("Mining"), 1e-6);
        bar("+100,000 Mining (0.00%)");
        assertEquals(20, book().level("Mining"));
        assertEquals(SkillLevels.total(20), book().xp("Mining"), 1e-6);
    }

    @Test void pastTheMaximumAndBehindACap() {
        double all = SkillLevels.total(60) + 1_000_000;
        menu("Mining LX", "Max Skill level reached!", String.format(Locale.ROOT, "          %,.1f", all));
        assertTrue(run("mining 61").endsWith("past the maximum"));
        bar("+10 Mining (1,000,010/0)");
        assertEquals(all + 10, book().xp("Mining"), 1e-6);
        assertTrue(values.get(SkillTracker.NEXT_LEVEL).isEmpty());

        menu("Taming LI", "Progress to Level LII: 6,428.9%", "295,729,633/4.6M");
        assertTrue(refuse("taming 60").contains("raise its level cap"));
    }

    /** VERIFIED in form 2026-12-17 (amounts made up): a skill at its own maximum below 60 counts from that level. */
    @Test void aLowerMaximumCountsFromThatLevel() {
        book().read(SkillXp.tab(" Foraging 57: MAX").orElseThrow());
        bar("+12.4 Foraging (2,000,012/0)");
        assertEquals(SkillLevels.total(57) + 2_000_012, book().xp("Foraging"), 1e-6);
        bar("+12.4 Foraging (2,000,024/0)");
        assertEquals(SkillLevels.total(57) + 2_000_024, book().xp("Foraging"), 1e-6);
        assertEquals(57, book().level("Foraging"));
    }

    @Test void theMiningLevelIsKnownWhateverWasTrainedLast() {
        var mining = ValueKey.of("skill.mining.level", Long.class); // the key the reforge helper reads
        assertTrue(values.get(mining).isEmpty(), "unknown is not level 0");
        menu("Mining XXIX", "Progress to Level XXX: 10%", "120,000/1.2M");
        assertEquals(29L, values.get(mining).orElseThrow());
        bar("+5 Combat (5/50,000)");
        assertEquals(29L, values.get(mining).orElseThrow());
        game.warp("mini2", "hub", "Apple", APPLE);
        game.ticks(100);
        assertEquals(29L, values.get(mining).orElseThrow(), "kept over a warp, no gain needed");
        bar("+1,080,000 Mining (0/1,300,000)");
        assertEquals(30L, values.get(mining).orElseThrow());
        game.warp("mini3", "hub", "Pear", PEAR);
        game.ticks(100);
        assertTrue(values.get(mining).isEmpty(), "another profile, another level");
    }

    @Test void theHuntingLevelTooForTheAttributeList() {
        var hunting = ValueKey.of("skill.hunting.level", Long.class);
        assertTrue(values.get(hunting).isEmpty());
        menu("Hunting XIV", "Progress to Level XV: 10%", "12,000/120k");
        assertEquals(14L, values.get(hunting).orElseThrow());
        game.warp("mini3", "hub", "Pear", PEAR);
        game.ticks(100);
        assertTrue(values.get(hunting).isEmpty());
    }

    @Test void theTabListCorrectsOnlyLevelsGainedElsewhere() {
        menu("Mining XIX", "Progress to Level XX: 10%", "20,000/200k");
        book().read(SkillXp.tab(" Mining 19: 9%").orElseThrow());
        assertEquals(SkillLevels.total(19) + 20_000, book().xp("Mining"), 1e-6, "rounded or late, so ignored");
        book().read(SkillXp.tab(" Mining 21: 50%").orElseThrow());
        assertEquals(21, book().level("Mining"));
        assertEquals(SkillLevels.total(21) + SkillLevels.cost(22) / 2.0, book().xp("Mining"), 1e-6);
    }

    @Test void aDamagedLevelDoesNoHarm() {
        var saved = game.kernel().services().get(Trackers.class).tracker(Id.of("skill_levels"));
        for (double level : new double[] {1e12, -1e12, 0}) {
            saved.replace("xp.Mining", 5_000);
            saved.replace("level.Mining", level);
            bar("+10 Mining (10.00%)");
            bar("+10 Mining (10/0)");
            assertTrue(book().level("Mining") <= SkillLevels.LAST);
        }
    }

    @Test void levelTable() {
        assertEquals(55_172_425, SkillLevels.total(50));
        assertEquals(111_672_425, SkillLevels.total(60));
        assertEquals(7_600_000, SkillLevels.cost(61));
        assertEquals(13_600_000, SkillLevels.cost(71));
        assertEquals(14_800_000, SkillLevels.cost(72), "the step doubles after 71, as in the common table");
        assertEquals(60, SkillLevels.at(111_672_425));
        assertEquals(59, SkillLevels.at(111_672_424));
        assertEquals(55, SkillLevels.forNeed(5_500_000));
        assertEquals(-1, SkillLevels.forNeed(123));
        assertTrue(SkillLevels.total(SkillLevels.LIMIT) > 0);
    }
}
