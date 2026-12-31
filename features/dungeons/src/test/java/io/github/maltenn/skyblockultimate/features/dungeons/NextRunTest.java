package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class NextRunTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();
    private final List<Map<String, Object>> entered = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("dungeons.next_run"))).toList())).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("dungeon.next_run_ready"), ready::add);
        game.services().triggers().listen(Id.of("dungeon.entered"), entered::add);
        game.warp("mini1", "dungeon_hub", "Apple", ONE);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void enter() { chat(NextRunPatterns.ENTERED.examples().getLast()); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(2);
    }

    @Test void warpAndReturn() {
        enter();
        assertEquals(Map.of("own", true, "master", true, "floor", "Floor I"), entered.getFirst());
        advance(4);
        assertTrue(values.get(NextRun.CARD).isEmpty());
        advance(1);
        assertEquals(25L, values.get(NextRun.CARD).orElseThrow());
        game.warp("mini2", "dungeon", "Apple", ONE);
        advance(7);
        assertTrue(values.get(NextRun.CARD).isEmpty());
        game.warp("mini3", "dungeon_hub", "Banana", "791d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(18L, values.get(NextRun.CARD).orElseThrow());
        advance(18);
        assertTrue(values.get(NextRun.LEFT).isEmpty());
        assertTrue(values.get(NextRun.CARD).isEmpty());
        assertEquals(List.of("Next dungeon ready"), lines);
        game.warp("mini4", "dungeon_hub", "Apple", ONE);
        advance(1);
        assertEquals(1, lines.size());
        assertEquals(1, ready.size());
    }

    @Test void expiresDisconnected() {
        enter();
        game.accept(new Facts.Connection(false));
        now = now.plusSeconds(30);
        game.warp("mini2", "dungeon_hub", "Apple", ONE);
        advance(1);
        assertTrue(ready.isEmpty() && lines.isEmpty() && values.get(NextRun.LEFT).isEmpty());
    }

    @Test void partyOptInAndRestart() {
        game.services().setParty(new Party() {
            public Optional<String> localName() { return Optional.of("Alex"); }
            public boolean available() { return false; }
            public boolean refresh() { throw new AssertionError(); }
            public Optional<String> name(String uuid) { return Optional.empty(); }
            public Optional<String> uuid(String name) { return Optional.empty(); }
            public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        enter();
        assertTrue(entered.isEmpty());
        settings.set(NextRun.PARTY, true);
        enter();
        assertEquals(false, entered.getFirst().get("own"));
        advance(15);
        chat(NextRunPatterns.ENTERED.examples().getFirst().replace("Chissl", "alex"));
        assertEquals(true, entered.getLast().get("own"));
        assertEquals(30L, values.get(NextRun.LEFT).orElseThrow());
    }

    @Test void entranceOnly() {
        settings.set(NextRun.IN_DUNGEON, true);
        enter();
        game.warp("mini2", "dungeon", "Apple", ONE);
        assertEquals(30L, values.get(NextRun.CARD).orElseThrow());
        chat(SplitCues.START.examples().getFirst());
        advance(3);
        assertTrue(values.get(NextRun.CARD).isEmpty());
        advance(27);
        assertTrue(lines.isEmpty());
    }

    @Test void readyInStartRoom() {
        settings.set(NextRun.IN_DUNGEON, true);
        enter();
        game.warp("mini2", "dungeon", "Apple", ONE);
        advance(30);
        assertEquals(List.of("Next dungeon ready"), lines);
        assertEquals(1, ready.size());
    }

    @Test void elapsedSidebarAlsoEndsStartRoom() {
        settings.set(NextRun.IN_DUNGEON, true);
        enter();
        game.warp("mini2", "dungeon", "Apple", ONE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (F4)"), GameText.of("Time Elapsed: 14s"))));
        advance(14);
        assertTrue(values.get(NextRun.CARD).isEmpty());
        assertEquals(16L, values.get(NextRun.LEFT).orElseThrow());
        advance(16);
        assertTrue(lines.isEmpty());
    }

    @Test void disableForgets() {
        enter();
        var enabled = Setting.toggle("dungeons.next_run.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(values.get(NextRun.LEFT).isEmpty());
        advance(30);
        assertTrue(ready.isEmpty());
    }
}
