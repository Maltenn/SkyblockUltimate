package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.AbilityAreas.*;
import static io.github.maltenn.skyblockultimate.features.combat.HealingPoolsTest.cloud;
import static io.github.maltenn.skyblockultimate.features.combat.PoolRings.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PoolRingsTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final Vec3 CENTRE = new Vec3(5, 64, 0);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(0, 64, 0);
    private int watches, entries;
    private boolean available = true;
    private final List<Map<String, Object>> found = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().value().equals("combat.ability_areas")).toList()));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return available; }
            public Subscription watchSent(Set<String> ids) {
                assertEquals(Set.of("minecraft:cloud"), ids);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().triggers().listen(Id.of("combat.healing_pool"), found::add);
        game.services().triggers().listen(Id.of("combat.healing_pool_entered"), ignored -> entries++);
        game.warp("mini1A", "crimson_isle", "Apple", PROFILE);
        assertEquals(1, watches);
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void burst(Vec3 centre, int first, int end) {
        for (int i = first; i < end; i++) game.kernel().events().post(cloud(centre, i, now));
    }

    private void ring() { burst(CENTRE, 0, 12); }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private Shape.Line first() { return (Shape.Line) shapes().getFirst(); }

    private void empty() {
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(POOLS).isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
        assertTrue(values.get(INSIDE).isEmpty());
    }

    @Test
    void edgeHealthAndEntry() {
        ring();
        assertEquals(48, shapes().size());
        for (var shape : shapes()) {
            var line = (Shape.Line) shape;
            assertFalse(line.throughWalls());
            assertEquals(1.5, CENTRE.add(0, .1, 0).distanceTo(line.from()), .0001);
        }
        var original = first();
        ring();
        game.ticks(3);
        assertSame(original, first());
        assertEquals(List.of(Map.of("distance", 5.0)), found);
        assertEquals(5.0, values.get(DISTANCE).orElseThrow());
        assertFalse(values.get(INSIDE).orElseThrow());
        var hp = values.publish(SkyblockValues.HEALTH);
        values.publish(SkyblockValues.MAX_HEALTH).set(100L);
        hp.set(61L);
        game.ticks(1);
        assertEquals(48, shapes().size());
        hp.set(60L);
        game.ticks(1);
        assertEquals(0xFF55FF7F, first().argb());
        var label = (Shape.Label) shapes().getLast();
        assertFalse(label.throughWalls());
        assertEquals("Heal", label.text());
        assertEquals(1.5, label.position().y() - CENTRE.y());
        settings.set(POOL_LOW, 0L);
        assertEquals(48, shapes().size());
        settings.set(POOL_LOW, 60L);
        settings.set(POOL_COLOR, "bad");
        feet = CENTRE;
        game.ticks(1);
        assertEquals(48, shapes().size());
        assertEquals(0x7F55FFFF, first().argb());
        assertTrue(values.get(INSIDE).orElseThrow());
        feet = CENTRE.add(3.14, 0, 0);
        game.ticks(1);
        assertEquals(3.1, values.get(DISTANCE).orElseThrow());
        feet = CENTRE;
        game.ticks(1);
        assertEquals(1, entries);
        now = 1000;
        game.ticks(1);
        empty();
    }

    @Test
    void nearestThreeAndRange() {
        for (int i = 4; i > 0; i--) burst(new Vec3(i * 5, 64, 0), 0, 12);
        assertEquals(4, found.size());
        assertEquals(4L, values.get(POOLS).orElseThrow());
        assertEquals(144, shapes().size());
        assertEquals(6.5, first().from().x(), .001);
        values.publish(SkyblockValues.HEALTH).set(1L);
        values.publish(SkyblockValues.MAX_HEALTH).set(100L);
        game.ticks(1);
        assertEquals(145, shapes().size());
        assertEquals(0xFF55FF7F, first().argb());
        assertEquals(0xFF55FFFF, ((Shape.Line) shapes().get(48)).argb());
        assertEquals(5, ((Shape.Label) shapes().getLast()).position().x(), .001);
        settings.set(POOL_RANGE, 8L);
        assertEquals(1L, values.get(POOLS).orElseThrow());
        feet = CENTRE.add(0, 0, 10);
        game.ticks(1);
        empty();
    }

    @Test
    void petAndHookGates() {
        ring();
        var events = game.kernel().events();
        events.post(PetReading.identity("Frost Wisp", 100, false));
        empty();
        ring();
        assertEquals(48, shapes().size());
        events.post(PetReading.identity("Frost Wisp", 101, false));
        assertEquals(48, shapes().size());
        events.post(PetReading.identity("Droplet Wisp", 100, false));
        assertEquals(0, watches);
        ring();
        empty();
        settings.set(POOL_ANY_PET, true);
        assertEquals(1, watches);
        ring();
        assertEquals(48, shapes().size());
        events.post(PetReading.identity("", 0, true));
        empty();
        assertEquals(1, watches);
        settings.set(POOL_ANY_PET, false);
        assertEquals(0, watches);
        events.post(PetReading.identity("Subzero Wisp", 100, false));
        assertEquals(1, watches);
        settings.set(POOL, false);
        assertEquals(0, watches);
        available = false;
        settings.set(POOL, true);
        assertEquals(0, watches);
        game.warp("mini2A", "crimson_isle", "Apple", PROFILE);
        assertEquals(0, watches);
    }

    @Test
    void warpForgetsEvenPartialRingsAndRestoresHistory() {
        var history = game.kernel().services().get(PetHistory.class);
        history.remember(PROFILE, PetReading.identity("Glacial Wisp", 100, false));
        ring();
        assertEquals(48, shapes().size());
        game.warp("mini2A", "crimson_isle", "Apple", PROFILE);
        empty();
        assertEquals(1, watches);
        burst(CENTRE, 9, 12);
        empty();
        assertEquals(1, found.size());
        ring();
        assertEquals(2, found.size());
        game.warp("mini3A", "hub", "Apple", PROFILE);
        empty();
        assertEquals(0, watches);
        game.warp("mini3B", "crimson_isle", "Apple", PROFILE);
        assertEquals(1, watches);
        empty();
        ring();
        assertEquals(3, found.size());
        game.warp("mini4A", "kuudra", "Apple", PROFILE);
        assertEquals(0, watches);
        history.remember(PROFILE, PetReading.identity("Blaze", 100, false));
        game.warp("mini5A", "crimson_isle", "Apple", PROFILE);
        assertEquals(0, watches);
        ring();
        empty();
        assertEquals(3, found.size());
        assertEquals(0, entries);
    }

    @Test
    void theLineToThePoolIsForLowHealthOnly() {
        settings.set(AbilityAreas.POOL_LINE, true);
        ring();
        values.publish(SkyblockValues.MAX_HEALTH).set(100L);
        var hp = values.publish(SkyblockValues.HEALTH);
        hp.set(90L);
        game.ticks(1);
        assertTrue(shapes().stream().noneMatch(Shape.Lead.class::isInstance));
        hp.set(40L);
        game.ticks(1);
        assertEquals(CENTRE.add(0, .1, 0), assertInstanceOf(Shape.Lead.class, shapes().getLast()).to());
        feet = CENTRE;
        game.ticks(1);
        assertTrue(shapes().stream().noneMatch(Shape.Lead.class::isInstance), "Not inside it");
    }
}
