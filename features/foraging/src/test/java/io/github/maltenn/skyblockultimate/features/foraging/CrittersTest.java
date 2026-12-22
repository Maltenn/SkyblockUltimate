package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import io.github.maltenn.skyblockultimate.api.ui.Element;

class CrittersTest {
    private static final SeenEntity FISH = new SeenEntity(1, SeenEntity.BODY, "minecraft:tadpole", 10, 64, 0, .5, .3);
    private static final SeenEntity LEAF = new SeenEntity(2, SeenEntity.BODY, "minecraft:shulker", 14, 64, 0, 1, 1, "green", 1L);
    private static final Setting<Boolean> ENABLED = Setting.toggle("foraging.critters.enabled", true);
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(0, 64, 0);

    @BeforeEach void start() { open(null); }

    private void open(String saved) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.critters"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        if (saved != null) game.kernel().settings().loadJson(saved);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_2");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    @Test void liveShapesAlertsAndSwitches() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.critter_seen"), events::add);
        var alerts = new ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(alerts::add));
        assertEquals(Element.EMPTY, CritterCard.render(values));
        read(FISH, LEAF, new SeenEntity(3, SeenEntity.BODY, "minecraft:shulker", 5, 64, 0, 1, 1, "purple", 1L));
        assertEquals(4, marks().size());
        assertEquals(2, marks().stream().filter(s -> s instanceof Shape.Outline o && !o.throughWalls() && !o.filled()).count());
        assertEquals(2, marks().stream().filter(s -> s instanceof Shape.Label l && !l.throughWalls()).count());
        assertEquals(2L, values.get(Critters.NEARBY).orElseThrow());
        assertEquals("Birries", values.get(Critters.NEAREST).orElseThrow());
        assertEquals(10.0, values.get(Critters.DISTANCE).orElseThrow());
        assertTrue(CritterCard.render(values).toString().contains("10 m ←"));
        read(FISH, LEAF);
        assertEquals(2, events.size());
        assertEquals(List.of("Birries · 10m", "Hideonleaf · 14m"), alerts);
        game.kernel().settings().set(Critters.HIDEONLEAF, false);
        assertEquals(2, marks().size());
        assertEquals(Set.of("minecraft:tadpole"), game.session().mobs().watchedBodies());
        game.kernel().settings().set(Critters.COLOR, "broken,birries=123456");
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Outline o && o.argb() == 0xFF123456));
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(marks().isEmpty());
        assertTrue(values.get(Critters.NEARBY).isEmpty());
        assertTrue(values.get(CritterCard.KEY).isEmpty());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    @Test void repeatedNameRespectsSettingsAndIsland() {
        var body = new SeenEntity(4, SeenEntity.MOB, null, 9, 64, 0, 1, 1);
        var tag = new SeenEntity(5, SeenEntity.NAME_TAG, "[Lv5] Hideonleaf 20/20❤", 9, 65, 0, 1, 1);
        read(body, tag);
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        game.kernel().settings().set(Critters.HIDEONLEAF, false);
        read(body, tag);
        assertEquals(0L, values.get(Critters.NEARBY).orElseThrow());
        game.kernel().settings().set(Critters.HIDEONLEAF, true);
        read(body, tag);
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        location("foraging_3");
        read(body, tag);
        assertEquals(0L, values.get(Critters.NEARBY).orElseThrow());
    }

    @Test void namedMobAndIslandChanges() {
        read(new SeenEntity(4, SeenEntity.MOB, null, 9, 64, 0, 1, 1),
                new SeenEntity(5, SeenEntity.NAME_TAG, "[Lv5] Hideonleaf 20/20❤", 9, 65, 0, 1, 1));
        assertEquals("Hideonleaf", values.get(Critters.NEAREST).orElseThrow());
        location("foraging_3");
        assertTrue(marks().isEmpty());
        assertEquals(Set.of("minecraft:shulker"), game.session().mobs().watchedBodies());
        read(new SeenEntity(6, SeenEntity.BODY, "minecraft:shulker", 8, 64, 0, 1, 1, "yellow", 1L));
        assertEquals("Hideonsun", values.get(Critters.NEAREST).orElseThrow());
        location("hub");
        read(FISH);
        assertTrue(marks().isEmpty());
        assertTrue(values.get(Critters.NEARBY).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test void emptyPlacesAndSavedSettings() {
        read(FISH);
        read();
        assertTrue(marks().stream().anyMatch(Shape.Beam.class::isInstance));
        assertEquals(1L, values.get(Critters.KNOWN).orElseThrow());
        feet = new Vec3(5, 64, 0);
        read();
        assertTrue(marks().isEmpty());
        feet = new Vec3(0, 64, 0);
        now = 119_999;
        read();
        assertTrue(values.get(Critters.NEXT).isEmpty());
        now++;
        read();
        assertEquals(10.0, values.get(Critters.NEXT).orElseThrow());
        now++;
        read(LEAF);
        location("hub");
        healthy();
        open(game.kernel().settings().toJson());
        read();
        assertEquals(2L, values.get(Critters.KNOWN).orElseThrow());
        assertEquals(2, marks().stream().filter(Shape.Beam.class::isInstance).count());
    }

    @Test void catchesCheckPlacesAndExpireCard() {
        var caught = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.critter_caught"), caught::add);
        read(LEAF);
        feet = new Vec3(7, 64, 0);
        read();
        game.services().triggers().fire(Id.of("foraging.shard_gained"), Map.of("name", "Hideonleaf", "count", 1));
        assertEquals(1L, values.get(Critters.SESSION).orElseThrow());
        assertEquals(1L, values.get(Critters.TOTAL).orElseThrow());
        assertEquals(List.of(Map.of("kind", "hideonleaf", "count", 1L, "session", 1L)), caught);
        assertTrue(marks().isEmpty());
        assertTrue(CritterCard.render(values).toString().contains("Caught 1"));
        now = 10_000;
        read();
        assertEquals(Element.EMPTY, CritterCard.render(values));
    }
}
