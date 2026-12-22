package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophySpots.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrophySpotsTest {
    private static final Vec3 ORE = new Vec3(0, 118, 0), VENT = new Vec3(10, 118, 0);
    private static final String SPONGE = "minecraft:sponge";
    private static final String AREA = "Blazing Volcano";
    private static final SkyblockItem ROD = new SkyblockItem("MAGMA_ROD", Optional.empty(), "Magma Rod",
            List.of(), 1, Optional.empty(), "FISHING ROD", false, Optional.empty(), 0, 0, false,
            Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private ValuePublisher<String> liquid, area;
    private long now = 1000;
    private int scans, probes, clouds, changes;
    private boolean available = true, visible = true;
    private Vec3 feet = ORE;
    private String replacement;
    private final List<Map<String, Object>> oreEvents = new ArrayList<>(), ventEvents = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var fishing = new GeneratedModule().modules().iterator().next();
        var only = fishing.features().stream().filter(f -> f.id().value().equals("fishing.trophy_spots")).toList();
        assertEquals(1, only.size());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(fishing.id(), Set.of(), only));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public List<VisibleBlock> near(Set<String> ids, int radius) {
                assertEquals(Set.of(SPONGE), ids);
                assertEquals(8, radius);
                scans++;
                return visible ? List.of(new VisibleBlock(SPONGE, ORE, 0, 0)) : List.of();
            }
            public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
                assertEquals(ORE, corner);
                assertEquals(0, low);
                assertEquals(0, high);
                probes++;
                return Optional.of(new BlockCube(corner, replacement == null ? List.of()
                        : List.of(new TargetBlock(replacement, corner))));
            }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                assertEquals(Set.of(SPONGE), ids);
                changes++;
                return () -> changes--;
            }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return available; }
            public Subscription watch(Set<String> ids) { return fail("No individual particle fallback"); }
            public Subscription watchSent(Set<String> ids) {
                assertEquals(Set.of("minecraft:cloud"), ids);
                clouds++;
                return () -> clouds--;
            }
        });
        values = game.session().values();
        held = values.publish(SkyblockValues.HELD_ITEM);
        liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        area = values.publish(SkyblockValues.AREA);
        game.services().triggers().listen(SULPHUR_ENTERED, oreEvents::add);
        game.services().triggers().listen(GEYSER_ENTERED, ventEvents::add);
        warp("crimson_isle");
    }

    private void warp(String mode) {
        game.warp("mini1", mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private void tick(int count) {
        for (int i = 0; i < count; i++) {
            now += 50;
            game.ticks(1);
        }
    }

    private void cloud() {
        game.kernel().events().post(GeyserSpotsTest.cloud(VENT, now));
    }

    private void hook(String variant, double x) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(
                new SeenEntity(55, SeenEntity.BODY, "minecraft:fishing_bobber", x, 118, 0, .2, .2, variant, 1L))));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void quiet() {
        assertEquals(0, clouds);
        assertEquals(0, changes);
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertFalse(game.session().mobs().wanted());
        empty();
    }

    private void empty() {
        assertTrue(shapes().isEmpty());
        for (var key : List.of(IN, GAP, IN_RANGE, DISTANCE)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void onlyCrimsonAndOnlyWhileFishing() {
        area.set(AREA);
        tick(40);
        quiet();
        for (String island : List.of("hub", "crystal_hollows")) {
            warp(island);
            held.set(ROD);
            area.set(AREA);
            tick(40);
            quiet();
        }
        assertEquals(0, scans);
        warp("crimson_isle");
        area.set(AREA);
        held.set(ROD);
        tick(10);
        assertEquals(1, scans);
        held.clear();
        tick(199);
        assertEquals(1, changes);
        assertEquals(1, clouds);
        tick(1);
        quiet();
        int after = scans;
        tick(40);
        assertEquals(after, scans);
    }

    @Test
    void movementCadenceAndSightCheckedReplacement() {
        held.set(ROD);
        tick(10);
        visible = false;
        feet = ORE.add(.49, 0, 0);
        tick(39);
        assertEquals(1, scans);
        assertEquals(1, probes);
        tick(1);
        assertEquals(2, scans);
        assertTrue(values.get(IN_RANGE).orElseThrow());
        feet = ORE.add(.99, 0, 0);
        tick(9);
        assertEquals(2, scans);
        tick(1);
        assertEquals(3, scans);
        replacement = "minecraft:stone";
        tick(30);
        assertEquals(3, probes);
        empty();
    }

    @Test
    void minedAndUnseen() {
        held.set(ROD);
        tick(10);
        assertTrue(values.get(IN_RANGE).orElseThrow());
        visible = false;
        game.kernel().events().post(new BlockChanged(SPONGE, "minecraft:air", ORE, now));
        empty();
        game.kernel().events().post(new BlockChanged("minecraft:air", SPONGE, ORE, now));
        tick(50);
        empty();
    }

    @Test
    void packetHookAndArea() {
        liquid.set("lava");
        area.set("Volcano");
        cloud();
        cloud();
        tick(10);
        assertEquals(0, clouds);
        assertTrue(values.get(IN_RANGE).orElseThrow());
        available = false;
        area.set(AREA);
        tick(10);
        assertEquals(0, clouds);
        available = true;
        tick(2);
        assertEquals(1, clouds);
        cloud();
        tick(2);
        assertTrue(values.get(DISTANCE).isEmpty());
        cloud();
        tick(2);
        assertEquals(10L, values.get(DISTANCE).orElseThrow());
        assertTrue(values.get(IN).isEmpty());
        hook("", 10);
        assertTrue(values.get(IN).isEmpty());
        hook("own", 10);
        assertTrue(values.get(IN).orElseThrow());
        area.set("Magma Chamber");
        assertEquals(0, clouds);
        assertTrue(values.get(DISTANCE).isEmpty());
        assertTrue(values.get(IN_RANGE).orElseThrow());
    }

    private void both() {
        area.set(AREA);
        liquid.set("lava");
        hook("own", 10);
        cloud();
        cloud();
        tick(10);
        assertTrue(values.get(IN_RANGE).orElseThrow());
        assertEquals(0., values.get(GAP).orElseThrow());
        assertTrue(values.get(IN).orElseThrow());
        assertEquals(4, shapes().size());
    }

    @Test
    void nearestDistanceAndEnteredGeyserAreIndependent() {
        both();
        hook("own", 20);
        for (int i = 0; i < 2; i++)
            game.kernel().events().post(GeyserSpotsTest.cloud(ORE.add(48, 0, 0), now));
        tick(2);
        hook("own", 48.1);
        assertTrue(values.get(IN).isEmpty());
        hook("own", 48);
        assertTrue(values.get(IN).orElseThrow());
        assertEquals(10L, values.get(DISTANCE).orElseThrow());
        assertEquals(48L, ventEvents.getFirst().get("distance"));
        available = false;
        tick(2);
        assertTrue(values.get(IN).isEmpty());
        assertEquals(0, clouds);
        assertTrue(values.get(IN_RANGE).orElseThrow());
    }

    @Test
    void warpNeedsFreshEvidenceAndBaselines() {
        both();
        warp("crimson_isle");
        empty();
        visible = false;
        tick(10);
        empty();
        visible = true;
        tick(40);
        both();
        assertTrue(oreEvents.isEmpty());
        assertTrue(ventEvents.isEmpty());
    }

    @Test
    void colorsLabelsSettingsAndShutdown() {
        both();
        for (var shape : shapes()) {
            switch (shape) {
                case Shape.Label l -> {
                    assertFalse(l.throughWalls() || l.showDistance());
                    assertTrue(Set.of("Sulphur · in range", "Geyser · bobber in").contains(l.text()));
                }
                case Shape.Outline o -> {
                    assertFalse(o.filled() || o.throughWalls());
                    assertEquals(0xFF7BE87B, o.argb());
                }
                case Shape.Round r -> {
                    assertFalse(r.sphere());
                    assertEquals(117.95, r.center().y());
                    assertEquals(2, r.radius());
                    assertEquals(0xFF7BE87B, r.argb());
                }
                default -> fail();
            }
        }
        feet = ORE.add(6.24, 0, 0);
        hook("own", 13);
        assertEquals(1.2, values.get(GAP).orElseThrow());
        assertEquals(5, shapes().size());
        for (var shape : shapes()) {
            if (shape instanceof Shape.Label l) assertTrue(l.showDistance() && !l.throughWalls());
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
        }
        assertTrue(shapes().contains(new Shape.Outline(new Box(ORE.add(-4,-4,-4), ORE.add(5,5,5)),
                0xFF7AA2F7, false, false)));
        var settings = game.kernel().settings();
        settings.set(LABELS, false);
        assertEquals(3, shapes().size());
        settings.set(BOX, false);
        assertEquals(2, shapes().size());
        settings.set(SULPHUR, false);
        assertEquals(0, changes);
        assertEquals(1, shapes().size());
        settings.set(GEYSER, false);
        quiet();
        settings.set(SULPHUR, true);
        settings.set(GEYSER, true);
        tick(10);
        settings.set(Setting.toggle("fishing.trophy_spots.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
    }

    @Test
    void entriesHaveIndependentCooldowns() {
        both();
        for (int i = 0; i < 3; i++) {
            feet = ORE.add(6, 0, 0);
            hook("own", 13);
            feet = ORE;
            hook("own", 10);
            assertEquals(i == 2 ? 2 : 1, oreEvents.size());
            assertEquals(oreEvents.size(), ventEvents.size());
            tick(100);
            cloud();
        }
        assertEquals(1L, oreEvents.getFirst().get("distance"));
        assertEquals(10L, ventEvents.getFirst().get("distance"));
    }
}
