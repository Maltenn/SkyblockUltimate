package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.DungeonCopilotPatterns;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonCopilot.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CopilotReplayTest {
    private long now;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> changes = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = Set.of("copilot", "score", "teammates", "blood", "door_keys", "callouts", "puzzle_status")
                .stream().map(s -> Id.of("dungeons." + s)).toList();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> ids.contains(f.id())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(CHANGE, changes::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void board(String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of("The Catacombs (F7)", "Time Elapsed: " + time, "Cleared: 100%", "[M] Player1 1,234❤")
                        .stream().map(GameText::of).toList()));
    }

    private void expect(String line) {
        for (int i = 0; i < 25; i++) {
            now += 50;
            game.ticks(1);
        }
        assertEquals(line, values.get(TEXT).orElse(""));
        assertEquals(!line.isEmpty(), values.get(STEP).isPresent());
        assertEquals(!line.isEmpty(), values.get(CARD).isPresent());
    }

    @Test void ready() {
        for (var pattern : List.of(DungeonCopilotPatterns.READY, DungeonCopilotPatterns.COUNTDOWN)) {
            var evidence = game.session().patterns().entries().stream()
                    .filter(entry -> entry.declared().equals(pattern)).findFirst().orElseThrow();
            assertTrue(evidence.source().startsWith("SkyHanni DungeonCopilot.kt"));
            assertEquals(io.github.maltenn.skyblockultimate.domain.text.Confidence.OBSERVED, evidence.confidence());
        }
        game.accept(tab("0", 0, 0, 0));
        board("0s");
        game.accept(chat(DungeonCopilotPatterns.COUNTDOWN.examples().getFirst()));
        expect("Ready up");
        game.accept(chat("Player21 is now ready!"));
        expect("Ready up");
        game.accept(chat("[VIP] Player2 is now ready!"));
        expect("");
    }

    private void key() {
        board("10s");
        game.accept(chat(SplitCues.START.examples().getFirst()));
        game.ticks(5);
        var blocks = new ArrayList<SeenEntity>();
        for (int x = -1; x <= 1; x++) for (int y = 64; y < 68; y++) {
            blocks.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:coal_block", x, y, 3, 0, 0));
        }
        game.accept(new Facts.Entities("Player2", 0, 64, 0, blocks));
        game.accept(chat("A Wither Key was picked up!"));
    }

    @Test void door() {
        key();
        expect("Open the Wither door · 4 m");
        settings.set(DISTANCES, false);
        expect("Open the Wither door");
        assertEquals(1, changes.size());
        game.accept(chat("Player1 opened a WITHER door!"));
        expect("");
    }

    @Test void baseline() {
        key();
        expect("Open the Wither door · 4 m");
        location("hub");
        expect("");
        location("dungeon");
        key();
        expect("Open the Wither door · 4 m");
        assertEquals(1, changes.size());
    }

    @Test void blood() {
        board("10s");
        game.accept(tab("50", 4, 3, 0));
        game.accept(chat("The BLOOD DOOR has been opened!"));
        expect("");
        game.accept(chat("[BOSS] The Watcher: You have proven yourself. You may pass."));
        expect("Find 4 more secrets");
        game.accept(tab("100", 8, 3, 0));
        expect("Enter the boss");
        assertEquals("find_secrets", changes.getLast().get("previous"));
        game.accept(chat(SplitCues.ENTRY.examples().getLast()));
        expect("");
    }

    private void off(String feature) {
        settings.set(Setting.toggle("dungeons." + feature + ".enabled", true), false);
        game.kernel().features().refresh();
    }

    @Test void missingOwners() {
        off("callouts");
        off("door_keys");
        game.accept(tab("100", 8, 5, 0));
        key();
        expect("");
        game.accept(chat(DungeonCallouts.BLOOD_DONE.examples().getFirst()));
        expect("Enter the boss");
        game.accept(chat(SplitCues.ENTRY.examples().getFirst()));
        expect("");
    }

    @Test void ghost() {
        game.accept(tab("100", 8, 5, 0));
        key();
        expect("Open the Wither door · 4 m");
        game.accept(chat(" ☠ Player2 was killed by Crypt Lurker and became a ghost."));
        expect("You come back when the boss starts");
        game.accept(chat(" ❣ Player2 was revived by Player1!"));
        expect("Open the Wither door · 4 m");
    }

    private void dies() {
        board("10s");
        game.accept(chat(SplitCues.START.examples().getFirst()));
        game.accept(new Facts.Entities("Player2", 0, 64, 0, List.of()));
        game.accept(chat(" ☠ Player2 was killed by Crypt Lurker and became a ghost."));
    }

    private void stones(int own, int mate) {
        var lines = new ArrayList<>(tab("50", 4, 3, 1).entries());
        lines.add(3, GameText.of(" Revive Stones: " + own));
        lines.add(2, GameText.of(" Revive Stones: " + mate));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines));
    }

    @Test void ownStoneThenTheMates() {
        stones(1, 1);
        dies();
        expect("Your Revive Stone brings you back");
        stones(0, 1);
        expect("Ask Player1 for a Revive Stone");
        game.accept(chat(SplitCues.ENTRY.examples().getFirst()));
        expect("Ask Player1 for a Revive Stone");
        stones(0, 0);
        expect("");
    }

    @Test void aGhostHearsNothingAfterTheRun() {
        stones(0, 0);
        dies();
        expect("You come back when the boss starts");
        game.accept(chat(DungeonStats.TEAM_SCORE.examples().getFirst()));
        expect("");
    }

    @Test void aWarpEndsTheLine() {
        stones(1, 0);
        dies();
        expect("Your Revive Stone brings you back");
        location("hub");
        expect("");
        location("dungeon");
        expect("");
    }

    @Test void hub() {
        location("hub");
        game.accept(chat(DungeonCopilotPatterns.COUNTDOWN.examples().getFirst()));
        expect("");
        assertTrue(changes.isEmpty());
    }

    @Test void disabled() {
        game.accept(chat(DungeonCopilotPatterns.COUNTDOWN.examples().getFirst()));
        expect("Ready up");
        off("copilot");
        expect("");
    }

    /** Without the score card the run is not finished any sooner. */
    @Test void theScoreCardOff() {
        off("score");
        board("10s");
        game.accept(tab("50", 4, 3, 0));
        game.accept(chat("The BLOOD DOOR has been opened!"));
        game.accept(chat("[BOSS] The Watcher: You have proven yourself. You may pass."));
        expect("Find 4 more secrets");
        game.accept(tab("100", 8, 3, 0));
        expect("Enter the boss");
        assertTrue(values.get(DungeonCard.HOST).isEmpty());
        assertTrue(game.said().stream().noneMatch(s -> s.contains("reached")), "S and S+ are the card's own lines");
    }

    @Test void theTeamCardOff() {
        off("teammates");
        game.accept(tab("100", 8, 5, 0));
        key();
        expect("Open the Wither door · 4 m");
        game.accept(chat(" ☠ Player2 was killed by Crypt Lurker and became a ghost."));
        expect("You come back when the boss starts");
        assertTrue(values.get(TeamCard.KEY).isEmpty());
    }
}
