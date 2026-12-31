package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Relics.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RelicsTest {
    private static final Vec3 CORNER = new Vec3(51, 7, 42);
    private static final Vec3 CENTER = CORNER.add(.5, .5, .5);
    private final List<Map<String, Object>> placed = new ArrayList<>();
    private final List<Map<String, Object>> lost = new ArrayList<>();
    private final List<Map<String, Object>> picked = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private long now;
    private Vec3 feet = new Vec3(50, 7, 40);
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.relics"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), v -> v.ifPresent(lines::add));
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("m77CK", "dungeon");
        floor("M7");
        game.services().triggers().listen(Id.of("dungeon.relic_placed"), placed::add);
        game.services().triggers().listen(Id.of("dungeon.relic_lost"), lost::add);
        game.services().triggers().listen(Id.of("dungeon.relic_picked"), picked::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().stream().allMatch(a -> a.startsWith("line ") || a.equals("sound LEVEL_UP")));
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 1m"))));
    }

    private void empty() { game.kernel().events().post(RelicWatchTest.EMPTY); }
    private void red() { game.kernel().events().post(RelicWatchTest.carry(8, "RED_KING_RELIC")); }
    private void place(long ms) {
        now += ms;
        game.kernel().events().post(new BlockUsed("minecraft:cauldron", CORNER, now));
        now += 100;
        empty();
    }

    private void clear() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        for (var key : List.of(CURRENT, SECONDS, LAST, LAST_SECONDS, LAST_TICKS, BEST, DELTA)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void marksAndBests() {
        empty();
        clear();
        red();
        assertEquals(List.of(Map.of("relic", "red")), picked);
        assertEquals("red", values.get(CURRENT).orElseThrow());
        now = 1450;
        game.ticks(2);
        assertEquals(1.4, values.get(SECONDS).orElseThrow());
        assertEquals(List.of(new Shape.Beam(CENTER, 0xFFFF5555),
                new Shape.Outline(Box.block(51, 7, 42), 0xC0FF5555, false, false),
                new Shape.Label(CENTER.add(0, 1.3, 0), "Red · 1.4s", 0xFFFFFFFF, false, false)),
                game.services().worldShapes().shapes());
        place(850);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(CURRENT).isEmpty());
        assertTrue(values.get(SECONDS).isEmpty());
        assertEquals("red", values.get(LAST).orElseThrow());
        assertEquals(2.3, values.get(LAST_SECONDS).orElseThrow());
        assertTrue(values.get(LAST_TICKS).isEmpty());
        assertTrue(values.get(DELTA).isEmpty());
        assertEquals(List.of(Map.of("relic", "red", "seconds", 2.3, "ticks", -1.0, "best", 2.3,
                "delta", 0.0, "new_best", false)), placed);
        assertEquals(List.of("Red relic 2.30s · first"), lines);
        game.accept(new Facts.Chat(GameText.of(" ☠ Defeated Necron in 6m 23s"), false));
        clear();
        empty();
        red();
        place(2180);
        assertEquals(2.18, values.get(BEST).orElseThrow());
        assertEquals(-.12, values.get(DELTA).orElseThrow());
        game.readLines();
        assertEquals("Red relic 2.18s · −0.12s, new best", lines.getLast());
        red();
        place(2480);
        assertEquals("Red relic 2.48s · +0.30s vs best", lines.getLast());
        assertEquals(3, lines.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void independentMarksAndMovement() {
        red();
        var world = game.services().worldShapes();
        settings.set(GUIDE_LINE, true);
        assertEquals(4, world.shapes().size());
        settings.set(BEAM, false);
        assertEquals(3, world.shapes().size());
        settings.set(OUTLINE, false);
        assertEquals(2, world.shapes().size());
        settings.set(TIMER, false);
        var line = new Shape.Line(feet.add(0, 1.62, 0), CENTER, 0xFFFF5555, false);
        assertEquals(List.of(line), world.shapes());
        feet = feet.add(.125, 0, 0);
        game.ticks(2);
        assertEquals(List.of(line), world.shapes());
        feet = feet.add(.125, 0, 0);
        game.ticks(2);
        assertEquals(feet.add(0, 1.62, 0), ((Shape.Line) world.shapes().getFirst()).from());
        place(1000);
        assertTrue(values.get(BEST).isEmpty());
        assertEquals(List.of("Red relic 1.00s · picked up earlier"), lines);
    }

    @Test
    void lossAndScope() {
        empty();
        red();
        empty();
        clear();
        assertEquals(List.of(Map.of("relic", "red")), lost);
        red();
        floor("F7");
        red();
        clear();
        floor("M7");
        red();
        location("hub1", "hub");
        red();
        clear();
        assertEquals(3, picked.size());
        assertTrue(placed.isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void pickupImmediatelyAfterEntryUsesEarlierInventoryBaseline() {
        empty();
        game.accept(new Facts.Chat(GameText.of("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"), false));
        red();
        place(1200);
        assertEquals(1.2, values.get(BEST).orElseThrow());
    }

    @Test
    void resets() {
        network(1);
        red();
        game.accept(new Facts.Chat(GameText.of("[BOSS] Bonzo: Gratz for making it this far..."), false));
        clear();
        red();
        game.kernel().events().post(new ProfileChanged(Optional.of("A"), "B"));
        clear();
        red();
        location("m78CK", "dungeon");
        network(2);
        clear();
        red();
        settings.set(Setting.toggle("dungeons.relics.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        clear();
        assertTrue(lost.isEmpty());
    }

    private void network(int i) {
        now += 1000;
        game.accept(new Facts.Network(now, 1000, null, null, null, null, null,
                20L * i, now, List.of(), null, 0));
    }

    @Test
    void ticksAndOptionalSound() {
        settings.set(LINE, false);
        settings.set(BEST_SOUND, true);
        empty();
        for (int i = 1; i <= 3; i++) {
            network(i);
            if (i == 2) red();
        }
        place(0);
        assertEquals(20.0, values.get(LAST_TICKS).orElseThrow(), .01);
        assertEquals(20.0, placed.getFirst().get("ticks"));
        red();
        place(900);
        assertEquals(List.of("sound LEVEL_UP"), game.alerts());
        assertTrue(lines.isEmpty());
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private List<String> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(shape -> ((Shape.Label) shape).text()).toList();
    }

    private void wait(int ticks) {
        for (int i = 0; i < ticks; i++) {
            now += 50;
            game.ticks(1);
        }
    }

    @Test
    void relicsAppearAfterNecronOnM7Only() {
        empty();
        floor("F7");
        chat("[BOSS] Necron: All this, for nothing...");
        assertTrue(labels().isEmpty());
        floor("M7");
        chat("[BOSS] Necron: All this, for nothing...");
        assertEquals(5, labels().size());
        assertTrue(labels().contains("Red · 2.1s"), labels().toString());
        assertEquals(42L, values.get(Relics.SPAWN).orElseThrow());
        wait(42);
        assertTrue(labels().contains("Red"), labels().toString());
        assertTrue(values.get(Relics.SPAWN).isEmpty());
        chat("Notch picked the Corrupted Green Relic!");
        assertFalse(labels().contains("Green"));
        red();
        assertEquals(1, labels().size(), "only the way to the cauldron");
        place(1000);
        assertEquals(List.of("Purple", "Blue", "Orange"), labels());
        wait(700);
        assertTrue(labels().isEmpty());
        chat("[BOSS] Necron: All this, for nothing...");
        location("mini2A", "dungeon");
        clear();
    }
}
