package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThunderSparksTest {
    private static final String HASH = SparkTextures.KNOWN.iterator().next();
    private ReplayHarness game;
    private Values values;
    private long now = 1000;

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        // Everything the marks can say. The defaults are in SettingsWordsTest.
        game.kernel().settings().set(ThunderSparks.MARK, "name");
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "crimson_isle");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private List<Map<String, Object>> listen(Id id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(id, events::add);
        return events;
    }

    private SeenEntity held(int id, String hash, double x) {
        return new SeenEntity(id, SeenEntity.HELD_HEAD, "texture:" + hash, x, 64, 0, .5, 2, 240L);
    }

    private void read(double playerX, SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", playerX, 64, 0, List.of(entities)));
    }

    private void empty() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(ThunderSparks.NEARBY).isEmpty());
        assertTrue(values.get(ThunderSparks.NEAREST).isEmpty());
        assertTrue(values.get(ThunderSparks.OLDEST).isEmpty());
    }

    @Test
    void depthTestedLabelsAndOneAlertPerBatch() {
        var appeared = listen(ThunderSparks.APPEARED);
        var near = held(1, HASH, -4.26);
        var far = held(2, HASH, 17);
        read(0, far, near);
        read(0, near, far);
        var shapes = game.services().worldShapes().shapes();
        assertEquals(3, shapes.size());
        int labels = 0;
        for (var shape : shapes) {
            if (shape instanceof Shape.Label label) {
                labels++;
                assertFalse(label.throughWalls());
                assertTrue(label.showDistance());
                assertEquals("Thunder Spark · 12s", label.text());
                assertEquals(0xffffe36e, label.argb());
            } else {
                var outline = assertInstanceOf(Shape.Outline.class, shape);
                assertTrue(outline.filled());
                assertFalse(outline.throughWalls());
                assertEquals(0x55ffe36e, outline.argb());
            }
        }
        assertEquals(1, labels);
        assertEquals(2L, values.get(ThunderSparks.NEARBY).orElseThrow());
        assertEquals(4.3, values.get(ThunderSparks.NEAREST).orElseThrow());
        assertEquals(12L, values.get(ThunderSparks.OLDEST).orElseThrow());
        assertEquals("Thunder Sparks · 2", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertEquals(1L, values.get(ValueKey.of("sbu.alert.line_count", Long.class)).orElseThrow());
        assertEquals(List.of(Map.of("count", 2, "x", -5, "y", 64, "z", 0)), appeared);
        game.kernel().settings().set(ThunderSparks.LABEL_RANGE, 17L);
        read(0, near, far);
        assertEquals(4, game.services().worldShapes().shapes().size());
        read(0);
        empty();
        read(0, near);
        assertEquals(2, appeared.size());
    }

    @Test
    void lastDistanceAndSessionBoundaries() {
        var collected = listen(ThunderSparks.PICKED_UP);
        var spark = held(1, "extra", 10);
        read(0, spark);
        empty();
        game.kernel().settings().set(ThunderSparks.TEXTURES, " EXTRA ");
        read(0, spark);
        assertEquals(1L, values.get(ThunderSparks.NEARBY).orElseThrow());
        read(10, spark, held(2, HASH, 16));
        read(0);
        assertEquals(List.of(Map.of("total", 1L)), collected);
        read(10, spark);
        location("mini2B", "crimson_isle");
        empty();
        read(0);
        assertEquals(1L, values.get(ThunderSparks.COLLECTED).orElseThrow());
        assertEquals(1L, values.get(ThunderSparks.MISSED).orElseThrow());
        location("mini3C", "hub");
        read(10, spark, held(2, HASH, 16));
        empty();
        assertTrue(values.get(ThunderSparks.COLLECTED).isEmpty());
        location("mini4D", "crimson_isle");
        assertEquals(0L, values.get(ThunderSparks.COLLECTED).orElseThrow());
    }

    private void thunderDies(int id) {
        thunderDies(id, "[Lv290] Thunder 1M/1M❤");
    }

    private void thunderDies(int id, String tag) {
        read(0, new SeenEntity(id, SeenEntity.MOB, null, 12, 64, 0, .6, 2),
                new SeenEntity(id + 1, SeenEntity.NAME_TAG, tag, 12, 66.3, 0, .5, 2));
        read(0, new SeenEntity(id, SeenEntity.DEAD, null, 12, 64, 0, .6, 2));
    }

    @Test
    void wornCandidateExpiresWhenANewDeathHasNoMatch() {
        var skull = new SeenEntity(3, SeenEntity.HEAD, "texture:worn", 18, 64, 0, .5, 2);
        thunderDies(10);
        read(0, skull);
        assertEquals("worn", values.get(ThunderSparks.CANDIDATE).orElseThrow());
        thunderDies(20);
        now += 5001;
        read(0, skull);
        assertTrue(values.get(ThunderSparks.CANDIDATE).isEmpty());
    }

    @Test
    void aCorruptedThunderLeavesSparksToo() {
        thunderDies(10, "[Lv290] aCorrupted Thundera 1M/1M❤");
        read(0, held(2, "unknown", 15));
        assertEquals("unknown", values.get(ThunderSparks.CANDIDATE).orElseThrow());
    }

    @Test
    void diagnosticUsesDeathPositionAndNeverLearns() {
        thunderDies(10);
        read(0, held(1, "far", 1));
        assertTrue(values.get(ThunderSparks.CANDIDATE).isEmpty());
        read(0, held(2, "unknown", 15));
        assertEquals("unknown", values.get(ThunderSparks.CANDIDATE).orElseThrow());
        empty();
        now += 5000;
        read(0, held(3, "late", 12));
        assertEquals("unknown", values.get(ThunderSparks.CANDIDATE).orElseThrow());
    }

    @Test
    void privateIslandsOnlyOnAStrandedProfile() {
        location("mini5E", "dynamic");
        read(0, held(1, HASH, 5));
        assertFalse(game.session().mobs().wanted());
        values.publish(SkyblockValues.PROFILE_MODE).set("Stranded");
        assertTrue(game.session().mobs().wanted());
        read(0, held(1, HASH, 5));
        assertEquals(1L, values.get(ThunderSparks.NEARBY).orElseThrow());
    }

    @Test
    void aStrandedSessionOutlivesAWarpToTheSameIsland() {
        location("mini5E", "dynamic");
        var mode = values.publish(SkyblockValues.PROFILE_MODE);
        mode.set("Stranded");
        read(10, held(1, HASH, 10));
        read(10);
        assertEquals(1L, values.get(ThunderSparks.COLLECTED).orElseThrow());
        // The sidebar names the mode only after the arrival.
        mode.clear();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini6F", "dynamic");
        mode.set("Stranded");
        assertEquals(1L, values.get(ThunderSparks.COLLECTED).orElseThrow());
        location("mini7G", "crimson_isle");
        assertEquals(0L, values.get(ThunderSparks.COLLECTED).orElseThrow());
    }
}
