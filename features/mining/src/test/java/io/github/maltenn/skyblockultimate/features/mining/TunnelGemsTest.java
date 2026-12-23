package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.TunnelGems.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TunnelGemsTest {
    private static final String BLACK = "minecraft:black_stained_glass";
    private static final String RED = "minecraft:red_stained_glass_pane";
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private static final String AREA = "Glacite Tunnels";
    @TempDir Path folder;
    private ReplayHarness game;
    private SettingsPersistence disk;
    private Settings settings;
    private Values values;
    private Vec3 feet = pos(0);
    private TargetBlock target;
    private int learned, arrived, reads;
    private long now;
    private Look look = new Look(0, 0);

    @BeforeEach
    void start() {
        // Keep commission completion and daily king alerts out of the silent-feature check.
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("mining.tunnel_gems")))
                .findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        settings = game.kernel().settings();
        settings.set(TunnelGems.SHOW, "all");
        disk = new SettingsPersistence(game.kernel().settings(), folder.resolve("settings.json"),
                Runnable::run, message -> fail(message));
        disk.load();
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
            @Override public Optional<Look> look() { return Optional.ofNullable(look); }
            @Override public boolean targetAvailable() { return target != null; }
            @Override public Optional<TargetBlock> target() { reads++; return Optional.ofNullable(target); }
        });
        game.services().triggers().listen(Id.of("mining.tunnel_gem_learned"), data -> learned++);
        game.services().triggers().listen(Id.of("mining.tunnel_gem_arrived"), data -> arrived++);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini12B", MINES, AREA);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private void enter(String server, String island, String area) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")), GameText.of("⏣ " + area))));
    }

    private void commission(String job) {
        var lines = List.of("               Info", "Area: Dwarven Mines", "Commissions:", " " + job);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private static Vec3 pos(int x) { return new Vec3(x, 100, 0); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private VeinCard card() { return values.get(CARD).orElseThrow(); }
    private String first() { return values.get(NEXT).orElseThrow(); }

    private void mine(String block, int x) {
        game.kernel().events().post(new BlockBroken(block, pos(x), now));
    }

    private void aim() {
        for (int x = 1; x <= 3; x++) {
            target = new TargetBlock(BLACK, pos(x));
            game.ticks(4);
        }
        game.ticks(10);
    }

    @Test
    void aimDepthAndArrivalHysteresis() {
        aim();
        aim();
        assertEquals(11, reads);
        assertEquals(1, learned);
        assertEquals(1, arrived);
        assertEquals("Onyx", first());
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        for (boolean walls : List.of(false, true, false)) {
            if (walls || settings.get(THROUGH_WALLS)) settings.set(THROUGH_WALLS, walls);
            assertEquals(2, shapes().size());
            assertEquals(walls, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).throughWalls());
            assertEquals(walls, assertInstanceOf(Shape.Label.class, shapes().getLast()).throughWalls());
        }
        feet = pos(10);
        game.ticks(10);
        feet = pos(0);
        game.ticks(10);
        assertEquals(1, arrived);
        feet = pos(20);
        game.ticks(10);
        feet = pos(0);
        game.ticks(10);
        assertEquals(2, arrived);
    }

    @Test
    void outsideAndUnavailable() {
        for (String island : List.of(MINES, MiningTab.MINESHAFT, MiningTab.CRYSTAL_HOLLOWS)) {
            enter("mini13A", island, island.equals(MINES) ? "Royal Mines" : AREA);
            aim();
            mine(BLACK, 2);
            assertTrue(values.get(KNOWN).isEmpty());
            assertTrue(shapes().isEmpty());
        }
        enter("mini14A", MINES, "Great Glacite Lake");
        target = null;
        assertEquals(0, learned);
        mine(BLACK, 2);
        game.ticks(10);
        assertEquals("Onyx", first());
        enter("mini14A", MINES, "Royal Mines");
        assertTrue(shapes().isEmpty());
        for (var key : List.of(CARD, KNOWN, NEXT, DISTANCE, WANTED, MISSING)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void openCollectorAndUnknown() {
        mine(RED, 2);
        game.ticks(10);
        settings.set(SHOW, "commission");
        assertTrue(shapes().isEmpty());
        for (String ore : List.of("Glacite", "Umber", "Tungsten")) {
            commission(ore + " Collector: 40%");
            assertEquals("", values.get(WANTED).orElseThrow());
        }
        commission("Onyx Gemstone Collector: 40%");
        assertEquals("Onyx", values.get(MISSING).orElseThrow());
        assertEquals(new VeinCard.Row("Onyx", "not seen yet", Tone.WARNING), card().rows().getFirst());
        mine(BLACK, 25);
        game.ticks(10);
        assertEquals("", values.get(MISSING).orElseThrow());
        assertEquals("Onyx", first());
        settings.set(SHOW, "all");
        assertEquals("Onyx", first());
        commission("Onyx Gemstone Collector: DONE");
        assertEquals("Ruby", first());
        assertEquals("", values.get(WANTED).orElseThrow());
    }

    @Test
    void noPositionAndDayOneGuidance() {
        feet = null;
        aim();
        mine(BLACK, 1);
        assertEquals(0, reads);
        assertEquals(0, learned);
        feet = pos(0);
        target = null;
        commission("Onyx Gemstone Collector: 40%");
        assertEquals(0, card().known());
        assertEquals("not seen yet", card().rows().getFirst().detail());
        assertTrue(shapes().isEmpty());
        mine(BLACK, 25);
        game.ticks(10);
        assertTrue(card().rows().getFirst().detail().endsWith("←"));
        look = new Look(-90, 0);
        game.ticks(10);
        assertTrue(card().rows().getFirst().detail().endsWith("↑"));
        settings.set(RANGE, 16L);
        assertTrue(shapes().isEmpty());
        assertEquals("", values.get(MISSING).orElseThrow());
    }

    @Test
    void waypointAndSwitches() {
        mine(BLACK, 2);
        game.ticks(10);
        assertEquals(2, shapes().size());
        var handle = game.services().waypoints().temporary(MINES, new Waypoint("Other", 3, 100, 0, -1));
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        assertEquals("Onyx", card().rows().getFirst().name());
        handle.close();
        settings.set(LABELS, false);
        assertEquals(1, shapes().size());
        settings.set(MARKERS, false);
        assertTrue(shapes().isEmpty());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(LEARN, false);
        mine(RED, 15);
        game.ticks(10);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
    }

    @Test
    void minedThenLeftAndServerReset() {
        mine(RED, 40);
        for (int i = 0; i < 5; i++) mine(BLACK, i);
        game.ticks(10);
        assertEquals("Onyx", first());
        feet = pos(12);
        now = 20_000;
        game.ticks(10);
        assertEquals("Ruby", first());
        assertTrue(card().rows().getLast().detail().contains("mined 20s ago"));
        settings.set(RECENT_SECONDS, 0L);
        assertEquals("Onyx", first());
        settings.set(RECENT_SECONDS, 120L);
        now = 65_000;
        game.ticks(10);
        assertTrue(card().rows().getLast().detail().contains("mined 1m ago"));
        enter("mini88B", MINES, AREA);
        game.ticks(10);
        assertEquals("Onyx", first());
    }

    @Test
    void saveThrottleFlushRestartReplaceAndClear() {
        mine(BLACK, 2);
        game.ticks(10);
        String one = settings.get(LEARNED);
        assertFalse(one.isBlank());
        mine(RED, 12);
        game.ticks(10);
        assertEquals(one, settings.get(LEARNED));
        enter("mini17C", MiningTab.CRYSTAL_HOLLOWS, "Jungle");
        disk.flush();
        clean();
        start();
        game.ticks(10);
        assertEquals(2, card().known());
        settings.set(LEARNED, one);
        assertEquals(1, card().known());
        look = null;
        game.ticks(10);
        assertTrue(card().rows().getFirst().detail().endsWith("m"));
        settings.set(LEARNED, "");
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(shapes().isEmpty());
    }
}
