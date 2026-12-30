package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.foraging.PlantKind.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class PlantsTest {
    private final List<Map<String, Object>> seen = new ArrayList<>(), picked = new ArrayList<>();
    private final Set<String> watched = new HashSet<>();
    private ReplayHarness game;
    private Values values;
    private long now;
    private final Vec3 pos = new Vec3(1, 64, 0);
    private final FakeSurvey sight = new FakeSurvey();

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.plants"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Plants.MARK, "name");
        game.services().setBlockChanges(new BlockChanges() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return () -> watched.removeAll(ids);
            }
        });
        game.services().setVisibleBlocks(sight);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("foraging.plant_seen"), seen::add);
        game.services().triggers().listen(Id.of("foraging.plant_picked"), picked::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_2");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private SeenEntity block(PlantKind kind, int x, Long n) {
        return new SeenEntity(0, SeenEntity.BLOCK, kind.block, x, 64, 0, 0, 0, null, n);
    }

    private void read(SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    @Test
    void correctIslandCountsAndLabels() {
        assertTrue(values.get(PlantCard.KEY).isEmpty());
        var ruby = block(RUBY_VEILSHROOM, 4, null);
        read(block(LUSHLILAC, 1, null), block(SEA_LUMIES, 2, 3L), block(SEA_LUMIES, 3, 2L), ruby);
        assertEquals(3, marks().size()); // no label on the Lushlilac
        assertTrue(marks().contains(new Shape.Outline(Box.block(1, 64, 0).grow(.002), 0x55FF55FF, true, false)));
        assertTrue(marks().contains(new Shape.Label(new Vec3(2.5, 65.3, .5), "Sea Lumies ×3", 0xFF55FFFF, false, true)));
        assertEquals(2L, values.get(Plants.NEARBY).orElseThrow());
        assertEquals(1L, values.get(Plants.LUSH).orElseThrow());
        assertEquals(1L, values.get(Plants.SEA).orElseThrow());
        assertEquals(0L, values.get(Plants.RUBY).orElseThrow());
        assertEquals(1.7, values.get(Plants.DISTANCE).orElseThrow());
        assertTrue(values.get(Plants.COUNTS).orElseThrow());
        assertEquals(2, values.get(PlantCard.KEY).orElseThrow().rows().size());
        assertEquals(3L, seen.getLast().get("count"));
        location("foraging_3");
        assertTrue(marks().isEmpty());
        assertEquals(Set.of(RUBY_VEILSHROOM.block), game.session().mobs().watchedBlocks());
        read(ruby);
        assertEquals(1L, values.get(Plants.RUBY).orElseThrow());
        location("hub");
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertTrue(marks().isEmpty());
    }

    @Test
    void changeFeedTracksRegrowthAndConfirmsDisappearance() {
        assertEquals(Set.of(SEA_LUMIES.block, LUSHLILAC.block), watched);
        read();
        var events = game.kernel().events();
        var growth = new BlockChanged("minecraft:air", LUSHLILAC.block, pos, now);
        events.post(growth);
        assertEquals(1, marks().size());
        events.post(new BlockUsed(LUSHLILAC.block, pos, now));
        assertTrue(marks().isEmpty());
        events.post(new BlockChanged(LUSHLILAC.block, "minecraft:azalea", pos, now));
        assertEquals(List.of(Map.of("kind", "Lushlilac")), picked);
        events.post(growth);
        assertEquals(1, marks().size());
        assertEquals(1, seen.size());
        location("foraging_3");
        assertEquals(Set.of(RUBY_VEILSHROOM.block), watched);
        location("hub");
        assertTrue(watched.isEmpty());
    }

    @Test
    void farPlantsInSight() {
        assertEquals(1, sight.open);
        assertEquals(96, sight.range);
        assertEquals(Set.of(SEA_LUMIES.block, LUSHLILAC.block), sight.ids);
        sight.see(SEA_LUMIES.block, "minecraft:water", 4, new Vec3(80, 60, 0), new Vec3(5, 64, 0), new Vec3(10, 90, 0));
        // The scan reads the area round the player and does not find the one at 5.
        read(block(LUSHLILAC, 1, null));
        assertEquals(3L, values.get(Plants.NEARBY).orElseThrow());
        assertEquals(2L, values.get(Plants.SEA).orElseThrow());
        assertTrue(marks().contains(new Shape.Outline(Box.block(80, 60, 0).grow(.002), 0x5555FFFF, true, false)));
        assertEquals(3, seen.size());
        sight.see(SEA_LUMIES.block, "minecraft:water", 2, new Vec3(80, 60, 0));
        game.ticks(10);
        assertEquals(0L, values.get(Plants.SEA).orElseThrow());
        game.kernel().settings().set(Plants.FAR_RANGE, 0L);
        assertEquals(0, sight.open);
        game.kernel().settings().set(Plants.FAR_RANGE, 160L);
        assertEquals(160, sight.range);
        location("foraging_3");
        assertEquals(1, sight.open);
        assertEquals(Set.of(RUBY_VEILSHROOM.block), sight.ids);
        location("hub");
        assertEquals(0, sight.open);
        assertTrue(marks().isEmpty());
    }

    @Test
    void immediateSettingsAndDepthTestedBeam() {
        read(block(LUSHLILAC, 1, null), block(SEA_LUMIES, 2, 2L));
        var settings = game.kernel().settings();
        settings.set(Plants.SEA_LUMIES_MIN, 2L);
        assertEquals(3, marks().size());
        settings.set(Plants.LUSHLILAC, false);
        assertEquals(2, marks().size());
        settings.set(Plants.LUSHLILAC, true);
        settings.set(Plants.LUSHLILAC_COLOR, "801234ab");
        settings.set(Plants.BEAM, true);
        assertEquals(4, marks().size());
        for (var shape : marks()) {
            assertTrue(shape instanceof Shape.Outline o && !o.throughWalls()
                    || shape instanceof Shape.Label l && !l.throughWalls());
        }
        settings.set(Plants.LABELS, 0L);
        assertEquals(3, marks().size());
        assertTrue(marks().stream().allMatch(Shape.Outline.class::isInstance));
        assertTrue(marks().contains(new Shape.Outline(Box.around(pos.add(.5, .5, .5), .18, 64), 0x551234AB, true, false)));
        assertEquals(2, seen.size());
        settings.set(Plants.CARD, false);
        assertTrue(values.get(PlantCard.KEY).isEmpty());
    }

    @Test
    void olderReadStillMarksAndGoneConfirmsOnce() {
        read(block(SEA_LUMIES, 1, null));
        assertFalse(values.get(Plants.COUNTS).orElseThrow());
        assertEquals("Sea Lumies", ((Shape.Label) marks().getLast()).text());
        game.kernel().events().post(new BlockBroken(SEA_LUMIES.block, pos, now));
        assertTrue(marks().isEmpty());
        assertTrue(values.get(PlantCard.KEY).isEmpty());
        now = 100;
        read();
        read();
        assertEquals(1L, values.get(Plants.PICKED).orElseThrow());
        assertEquals(List.of(Map.of("kind", "Sea Lumies")), picked);
        assertTrue(values.get(Plants.DISTANCE).isEmpty());
    }

    @Test
    void refusedBreakReturnsAndUseCountsOnlyTheDrop() {
        var full = block(SEA_LUMIES, 1, 4L);
        read(full);
        game.kernel().events().post(new BlockBroken(SEA_LUMIES.block, pos, now));
        read(full);
        assertTrue(marks().isEmpty());
        now = 2100;
        game.ticks(10);
        assertEquals(2, marks().size());
        assertEquals(0L, values.get(Plants.PICKED).orElseThrow());
        game.kernel().events().post(new BlockUsed(SEA_LUMIES.block, pos, now));
        read(block(SEA_LUMIES, 1, 2L));
        assertEquals(List.of(Map.of("kind", "Sea Lumies", "amount", 2L)), picked);
        assertTrue(marks().isEmpty());
        assertEquals(1, seen.size());
    }

    /** The server takes the block the player digs, and the client predicts no break. */
    private void serverMined(String block, Vec3 at, String to, long millis) {
        game.session().minedBlocks().digging(at, millis);
        game.session().minedBlocks().changed(block, to, at, millis);
        game.kernel().events().post(new BlockChanged(block, to, at, millis));
    }

    @Test
    void pickCountsWhenOnlyTheServerTakesThePlant() {
        read(block(SEA_LUMIES, 1, 4L));
        serverMined(SEA_LUMIES.block, pos, "minecraft:air", now);
        read();
        read();
        assertEquals(1, picked.size());
    }
}
