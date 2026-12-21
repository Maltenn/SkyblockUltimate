package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.PrecisionTarget.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PrecisionTargetTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private long now;
    private int watches;
    private boolean available = true, crosshair = true;
    private Vec3 corner = new Vec3(0, 64, 0);
    private static final String ORE = "minecraft:gold_ore";

    @BeforeEach void start(@TempDir Path folder) {
        var m = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().equals(Id.of("mining.precision_target"))).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public boolean targetAvailable() { return crosshair; }
            public Optional<TargetBlock> target() {
                return Optional.ofNullable(corner).map(p -> new TargetBlock(ORE, p));
            }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> types) {
                assertEquals(Set.of("minecraft:crit", "minecraft:happy_villager"), types);
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(SpeedReadingTest.drill(9, 0));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void particle(boolean happy) {
        var p = corner == null ? new Vec3(0, 64, 0) : corner;
        game.kernel().events().post(new ParticleSeen(happy ? PrecisionSpot.HAPPY : PrecisionSpot.CRIT,
                p.add(.5, 1.05, .5), now));
    }

    private void tick(long millis) {
        now += millis;
        game.ticks(1);
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private void quiet() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        for (var key : List.of(LIVE, ON_TARGET, SIDE, BLOCK, CARD, PERK)) assertTrue(values.get(key).isEmpty());
    }

    private Shape.Outline mark() {
        return (Shape.Outline) game.services().worldShapes().shapes().getFirst();
    }

    @Test void colorsTriggersAndExpiry() {
        var hits = new ArrayList<Map<String, Object>>();
        var lost = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("mining.precision_on_target"), hits::add);
        game.services().triggers().listen(Id.of("mining.precision_lost"), lost::add);
        island("mining_3");
        particle(false);
        assertEquals("up", values.get(SIDE).orElseThrow());
        assertEquals("unknown", values.get(PERK).orElseThrow());
        assertEquals(SpreadMap.rgb(Tone.ACCENT), mark().argb() & 0xffffff);
        assertTrue(mark().filled());
        assertFalse(mark().throughWalls());
        var face = (Shape.Outline) game.services().worldShapes().shapes().getLast();
        assertFalse(face.filled() || face.throughWalls());
        assertEquals(65.01, face.box().min().y());
        particle(true);
        assertEquals(SpreadMap.rgb(Tone.SUCCESS), mark().argb() & 0xffffff);
        tick(200);
        particle(false);
        assertFalse(values.get(ON_TARGET).orElseThrow());
        particle(true);
        assertEquals(List.of(Map.of("block", ORE)), hits);
        tick(399);
        assertTrue(values.get(LIVE).orElseThrow());
        tick(51);
        quiet();
        assertEquals(List.of(Map.of("block", ORE, "seconds_on", .6)), lost);
    }

    @Test void gatesAndOff() {
        for (String mode : List.of("hub", "garden")) {
            island(mode);
            particle(false);
            assertEquals(0, watches);
            quiet();
        }
        for (String mode : List.of("mining_3", "crystal_hollows", "mineshaft", "combat_3")) {
            island(mode);
            quiet();
            assertEquals(1, watches);
            particle(false);
            assertTrue(values.get(LIVE).orElseThrow());
        }
        held.clear();
        particle(true);
        quiet();
        settings.set(TOOL_ONLY, false);
        particle(false);
        assertTrue(values.get(LIVE).orElseThrow());
        corner = null;
        particle(false);
        quiet();
        corner = new Vec3(0, 64, 0);
        crosshair = false;
        particle(false);
        quiet();
        crosshair = true;
        particle(true);
        settings.set(Setting.toggle("mining.precision_target.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, watches);
        quiet();
    }

    @Test void perkIsOnlyAHintAndStrayParticlesDoNotExtendHold() {
        island("mining_3");
        var tree = values.publish(Hotm.TREE);
        String name = "Precision Mining";
        tree.set(new Hotm.Tree(Map.of(name, new HotmPerk(name, 1, 1, HotmPerk.State.DISABLED, false, null))));
        particle(false);
        assertEquals("off", values.get(PERK).orElseThrow());
        tree.set(new Hotm.Tree(Map.of(name, new HotmPerk(name, 1, 1, HotmPerk.State.ENABLED, false, null))));
        assertEquals("enabled", values.get(PERK).orElseThrow());
        tick(300);
        var original = mark();
        game.kernel().events().post(new ParticleSeen(PrecisionSpot.HAPPY, corner.add(3, 0, 0), now));
        assertSame(original, mark());
        assertFalse(values.get(ON_TARGET).orElseThrow());
        settings.set(HOLD, 300L);
        quiet();
    }

    @Test void unavailable() {
        available = false;
        island("mining_3");
        particle(false);
        quiet();
        assertEquals(0, watches);
    }

    @Test void settingsCardAndSession() {
        island("mining_3");
        particle(true);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(FACE, false);
        settings.set(SIZE, 60L);
        settings.set(OPACITY, 20L);
        settings.set(HOLD, 1500L);
        assertEquals(1, game.services().worldShapes().shapes().size());
        assertEquals(.2, mark().box().min().x(), .00001);
        assertEquals(51, mark().argb() >>> 24);
        settings.set(HUD, true);
        game.showEveryCard();
        tick(1000);
        assertEquals(100L, values.get(BLOCK).orElseThrow());
        assertTrue(hud().contains("Precision"), hud());
        assertTrue(hud().contains("100% on target"), hud());
        corner = corner.add(1, 0, 0);
        tick(50);
        quiet();
        assertFalse(hud().contains("Precision"));
        particle(false);
        assertTrue(values.get(BLOCK).isEmpty());
        assertEquals(100L, values.get(SESSION).orElseThrow());
        settings.set(RESET, true);
        assertFalse(settings.get(RESET));
        assertTrue(values.get(SESSION).isEmpty());
        tick(1500);
        quiet();
        assertEquals(0L, values.get(SESSION).orElseThrow());
        island("combat_3");
        assertTrue(values.get(SESSION).isEmpty());
    }
}
