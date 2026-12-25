package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Disconnecting and rejoining the same run, against leaving it for another one. */
class RejoinTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";

    private Instant now = Instant.parse("2026-12-22T12:00:00Z");
    private Instant runStart = now;
    private String server = "1DV";
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        join();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void join() {
        game.warp("mini" + server, "dungeon", "Apple", PROFILE);
    }

    /** Away for a minute, by way of the Dungeon Hub, then back into the same run. */
    private void rejoin() {
        seconds(30);
        game.warp("mini9A", "dungeon_hub", "Apple", PROFILE);
        game.ticks(20);
        seconds(30);
        join();
        side();
    }

    private void nextRun(String next) {
        server = next;
        join();
        runStart = now;
        seconds(2);
        side();
    }

    private void seconds(int count) {
        now = now.plusSeconds(count);
        game.ticks(20);
    }

    private void side() {
        long t = now.getEpochSecond() - runStart.getEpochSecond();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("12/22/26 m" + server,
                " ⏣ The Catacombs (F7)", "Time Elapsed: " + t / 60 + "m " + t % 60 + "s", "Cleared: 95% (300)")
                .map(GameText::of).toList()));
        game.ticks(20);
    }

    private void tab(String... lines) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of(lines).map(GameText::of).toList()));
        game.ticks(20);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
        game.ticks(2);
    }

    private List<Map<String, Object>> listen(String id) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private Object value(String id) {
        return values.get(Id.of(id)).orElse(null);
    }

    @Test
    void theScoreIsAnnouncedOncePerRun() {
        var reached = listen("dungeon.score_reached");
        String[] done = {"Secrets Found: 100%", "Completed Rooms: 40", "Crypts: 5"};
        seconds(100);
        side();
        tab(done);
        assertEquals(2, reached.size(), () -> String.valueOf(value("dungeon.score")));
        rejoin();
        tab(done);
        assertEquals(2, reached.size());
        nextRun("1DV");
        seconds(100);
        side();
        tab(done);
        assertEquals(4, reached.size());
    }

    @Test
    void theMimicStaysKilled() {
        var hint = listen("dungeon.mimic_missing");
        seconds(100);
        side();
        assertEquals(1, hint.size());
        chat("Party > [MVP+] Player1: Mimic dead!");
        chat("A Prince falls. +1 Bonus Score");
        assertEquals(3L, value("dungeon.bonus_points"));
        rejoin();
        assertEquals("killed", value("dungeon.mimic"));
        assertEquals(3L, value("dungeon.bonus_points"));
        assertEquals(1, hint.size());
        nextRun("2DV");
        assertEquals("open", value("dungeon.mimic"));
        assertEquals(0L, value("dungeon.bonus_points"));
    }

    @Test
    void theMilestoneIsNotForgotten() {
        var missing = listen("dungeon.milestone_short");
        seconds(100);
        side();
        String line = MilestonePatterns.LINE.examples().getFirst();
        chat(line);
        chat(line.replaceAll("[❶-❿]", "❸"));
        assertEquals(3L, value("dungeon.milestone"));
        rejoin();
        assertEquals(3L, value("dungeon.milestone"));
        chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        assertEquals(0, missing.size());
        nextRun("1DV");
        assertEquals(0L, value("dungeon.milestone"));
    }

    @Test
    void theSplitsRunOn() {
        side();
        chat(SplitCues.START.examples().getFirst());
        seconds(60);
        side();
        chat("The BLOOD DOOR has been opened!");
        assertEquals("Blood clear", value("dungeon.split"));
        rejoin();
        assertEquals("Blood clear", value("dungeon.split"));
        assertEquals(60.0, (Double) value("dungeon.split_seconds"), 3);
        nextRun("1DV");
        assertNull(value("dungeon.split"));
    }

    @Test
    void anOldGhostIsNoNews() {
        var died = listen("dungeon.teammate_died");
        String[] team = {"Party (2)", "[300] Alex (Mage L)", "[200] Steve (Healer XL)"};
        seconds(100);
        side();
        tab(team);
        seconds(1);
        side();
        team[2] = "[200] Steve (DEAD)";
        tab(team);
        seconds(1);
        side();
        assertEquals(1, died.size());
        rejoin();
        tab(team);
        seconds(1);
        side();
        assertEquals(1L, value("dungeon.team_dead"));
        assertEquals(1, died.size());
    }

    @Test
    void solvedPuzzlesAreNoNews() {
        var events = new ArrayList<Map<String, Object>>();
        for (String id : List.of("dungeon.puzzles_cleared", "dungeon.quiz_done", "dungeon.blaze_done")) {
            game.services().triggers().listen(Id.of(id), events::add);
        }
        seconds(100);
        side();
        tab("Puzzles: (2)", " Quiz: [✦]", " Higher Or Lower: [✦]");
        String[] solved = {"Puzzles: (2)", " Quiz: [✔]", " Higher Or Lower: [✔]"};
        tab(solved);
        assertEquals(3, events.size(), events::toString);
        rejoin();
        tab(solved);
        assertEquals(3, events.size());
        assertEquals("all_done", value("dungeon.puzzles_state"));
    }

    @Test
    void yourSecretsGoOn() {
        var results = listen("dungeon.my_secrets_final");
        seconds(100);
        side();
        tab("Secrets Found: 0");
        for (int found = 1; found <= 3; found++) {
            var block = new SeenEntity(200, SeenEntity.BLOCK, "minecraft:chest", 0, 64, 3, 1, 1);
            game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(block)));
            game.kernel().events().post(new ItemUsed(PuzzleStatusTest.item("TEST"), new Vec3(.5, 64.5, .5), new Vec3(0, 0, 1), 0));
            tab("Secrets Found: " + found);
        }
        assertEquals(3L, value("dungeon.my_secrets"));
        rejoin();
        tab("Secrets Found: 5");
        assertEquals(3L, value("dungeon.my_secrets"));
        assertEquals(2L, value("dungeon.others_secrets"));
        chat("Team Score: 287 (S)");
        game.ticks(110);
        assertEquals(1, results.size());
        assertEquals(3L, results.getFirst().get("secrets"));
        rejoin();
        tab("Secrets Found: 5");
        chat("Secrets Found: 3");
        assertEquals(1, results.size());
        nextRun("1DV");
        tab("Secrets Found: 1");
        assertEquals(0L, value("dungeon.my_secrets"));
    }
}
