package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AtomsTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("combat.atoms"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Atoms.MARK, "name");
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("crimson_isle");
    }

    @AfterEach void quiet() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
        assertTrue(values.get(ValueKey.of("sbu.alert.line", String.class)).isEmpty());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void hold(String id) {
        held.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private void read(double... xs) {
        var rows = new java.util.ArrayList<SeenEntity>();
        for (double x : xs) rows.add(new SeenEntity(rows.size() + 1, SeenEntity.HEAD,
                "texture:" + AtomKind.EXE.hash, x, 64, 0, .25, 1));
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void absent() {
        assertTrue(values.get(Atoms.NEAREST).isEmpty());
        assertTrue(values.get(Atoms.DISTANCE).isEmpty());
    }

    @Test void islandAndDemand() {
        read(1);
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        settings.set(Atoms.TOOL_ONLY, false);
        read(1);
        assertEquals(2, shapes().size());
        hold("ATOMINIZER");
        for (var island : List.of("hub", "kuudra", "combat_1")) {
            location(island);
            read(1);
            assertFalse(game.session().mobs().wanted());
            assertTrue(shapes().isEmpty());
            absent();
        }
    }

    @Test void graceDoesNotRestartForAnotherWeapon() {
        hold("VINERIP_LASSO");
        read(1);
        assertEquals("Exe", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        held.clear();
        now = 4999;
        game.ticks(1);
        hold("SWORD");
        assertTrue(game.session().mobs().wanted());
        assertEquals(2, shapes().size());
        now++;
        game.ticks(1);
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        absent();
    }

    @Test void harvestLabelsMeasuredBoxesAndReach() {
        hold("ATOMINIZER");
        settings.set(Atoms.COLOR_EXE, "zzzzzz");
        read(5.94, 6.3);
        var snapshot = shapes();
        assertEquals(List.of(new Shape.Outline(Box.around(new Vec3(5.94, 64, 0), .25, 1).grow(.02),
                        0xff55ff55, false, false),
                new Shape.Outline(Box.around(new Vec3(6.3, 64, 0), .25, 1).grow(.02), 0xff55ff55, false, false),
                new Shape.Label(new Vec3(5.94, 65.35, 0), "Exe · X", 0xff55ff55, false, false)), snapshot);
        assertEquals("Exe", values.get(Atoms.NEAREST).orElseThrow());
        assertEquals(5.9, values.get(Atoms.DISTANCE).orElseThrow());
        read(5.94, 6.3);
        assertSame(snapshot, shapes());
        settings.set(Atoms.GIVES, false);
        assertEquals("Exe", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        settings.set(Atoms.MARK, "outline");
        read(6.1);
        absent();
        assertEquals(1, shapes().size());
        settings.set(Atoms.EXE, false);
        assertTrue(shapes().isEmpty());
    }

    @Test void charmLineIsDepthTestedAndOnlyWhileHeld() {
        hold("CHARMINIZER");
        read(1, 4);
        assertEquals(6, shapes().size());
        assertNull(game.services().worldShapes().tagged().getFirst().category());
        assertEquals(new Shape.Line(new Vec3(1, 64.5, 0), new Vec3(4, 64.5, 0), 0xffffaa00, false), shapes().get(4));
        assertEquals(new Shape.Label(new Vec3(2.5, 64.5, 0), "Wai", 0xffffaa00, false, false), shapes().getLast());
        for (var shape : shapes()) {
            if (shape instanceof Shape.Label label) assertFalse(label.throughWalls());
            else if (shape instanceof Shape.Outline box) assertFalse(box.throughWalls());
            else assertFalse(assertInstanceOf(Shape.Line.class, shape).throughWalls());
        }
        settings.set(Atoms.PAIR, false);
        assertEquals(4, shapes().size());
        settings.set(Atoms.PAIR, true);
        held.clear();
        assertEquals(4, shapes().size());
    }

    @Test void warpNeedsFreshRows() {
        hold("ATOMINIZER");
        read(1);
        assertEquals(2, shapes().size());
        game.warp("mini2", "crimson_isle", "Apple", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        absent();
        assertTrue(shapes().isEmpty());
        hold("ATOMINIZER");
        read(2);
        assertEquals(2, shapes().size());
        assertEquals(2.0, values.get(Atoms.DISTANCE).orElseThrow());
    }
}
