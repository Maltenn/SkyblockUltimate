package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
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

class SpiritBearTest {
    private static final String THORN = "[BOSS] Thorn: Welcome Adventurers! I am Thorn...";
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private final Set<String> watched = new HashSet<>();
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> called = new ArrayList<>(), spawned = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now;
    private boolean available = true;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().equals(Id.of("dungeons.spirit_bear"))).toList()));
        values = game.kernel().services().get(Values.class);
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> ids) {
                assertTrue(watched.isEmpty());
                watched.addAll(ids);
                return watched::clear;
            }
        });
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("dungeon.bear_called"), called::add);
        game.services().triggers().listen(Id.of("dungeon.bear_spawned"), spawned::add);
        game.warp("mini1", "dungeon", "Apple", PROFILE);
    }

    @AfterEach void healthy() {
        game.accept(new Facts.Connection(false));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(watched.isEmpty());
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"))));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void lamp(int x, boolean on) {
        game.kernel().events().post(new BlockChanged(on ? BearLamps.COAL : BearLamps.LIGHT,
                on ? BearLamps.LIGHT : BearLamps.COAL, new Vec3(x, 77, 34), now));
    }
    private void advance(long ms) {
        now += ms;
        game.ticks(1);
    }
    private String card() { return values.get(SpiritBear.CARD).orElse(null); }

    @Test void twoRoundsAndEnd() {
        floor("F4");
        chat(THORN);
        assertEquals(BearLamps.IDS, watched);
        assertNull(card());
        lamp(5, true);
        assertEquals("1/25 kills", card());
        assertFalse(DungeonCard.now(values).isEmpty());
        lamp(7, true);
        assertEquals("in ~3.4s", card());
        advance(1100);
        lamp(7, true);
        assertEquals("in ~2.3s", card());
        assertEquals(2.3, values.get(SpiritBear.SECONDS).orElseThrow(), .001);
        assertEquals(List.of("Spirit Bear in 3.4s"), lines);
        assertEquals(List.of(Map.of("seconds", 3.4, "count", 1L)), called);
        advance(2300);
        assertEquals("up", card());
        assertTrue(values.get(SpiritBear.SECONDS).isEmpty());
        lamp(7, false);
        assertEquals("1/25 kills", card());
        game.ticks(61);
        lamp(7, true);
        advance(3400);
        assertEquals(2, lines.size());
        assertEquals(List.of(Map.of("count", 1L), Map.of("count", 2L)), spawned);
        chat(SplitCues.END.examples().getFirst());
        floor("F4");
        lamp(7, true);
        assertTrue(watched.isEmpty());
        assertNull(card());
        assertTrue(values.get(SpiritBear.STATE).isEmpty());
    }

    @Test void exactEvenWhenSlow() {
        floor("M4");
        lamp(5, true);
        assertEquals("1+ kills", card());
        assertEquals(30L, values.get(SpiritBear.NEEDED).orElseThrow());
        game.kernel().events().post(new ServerHeartbeat(1, now));
        lamp(7, true);
        for (int i = 2; i <= 68; i++) {
            advance(100);
            game.kernel().events().post(new ServerHeartbeat(i, now));
        }
        advance(10);
        assertEquals("in 0.1s", card());
        assertTrue(spawned.isEmpty());
        game.kernel().events().post(new ServerHeartbeat(69, now));
        advance(1);
        assertEquals("up", card());
        assertEquals(1, spawned.size());
    }

    @Test void lateFloor() {
        chat(THORN);
        lamp(5, true);
        assertTrue(values.get(SpiritBear.NEEDED).isEmpty());
        floor("M4");
        assertEquals("1/30 kills", card());
        floor("F5");
        chat(THORN);
        lamp(7, true);
        assertTrue(watched.isEmpty());
        assertNull(card());
        assertTrue(lines.isEmpty());
    }

    @Test void noBlocks() {
        available = false;
        floor("F4");
        chat(THORN);
        lamp(7, true);
        assertNull(card());
        assertTrue(watched.isEmpty() && lines.isEmpty());
    }

    @Test void freshConnectionCancelsSpawn() {
        floor("F4");
        lamp(7, true);
        game.kernel().events().post(new ConnectionSample(now, 1000, null, null, null, null, null,
                null, null, List.of(), null, 0, true));
        advance(3500);
        assertTrue(watched.isEmpty());
        assertTrue(spawned.isEmpty());
        assertNull(card());
        assertTrue(values.get(SpiritBear.SECONDS).isEmpty());
    }

    @Test void warpDropsFight() {
        floor("F4");
        lamp(7, true);
        game.warp("mini2", "dungeon_hub", "Apple", PROFILE);
        assertTrue(watched.isEmpty());
        game.warp("mini3", "dungeon", "Apple", PROFILE);
        floor("F4");
        advance(4000);
        assertNull(card());
        assertEquals(1, lines.size());
        assertTrue(spawned.isEmpty());
        lamp(7, true);
        assertEquals(1L, called.getLast().get("count"));
    }
}
