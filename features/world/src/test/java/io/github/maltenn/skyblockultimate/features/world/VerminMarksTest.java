package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class VerminMarksTest {
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;

    @BeforeEach
    void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_vermin"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules);
        values = game.kernel().services().get(Values.class);
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "rift", null));
        area("West Village");
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
    }

    private void equip(String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private static SeenEntity head(int id, String skin, double x) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:" + skin, x, 64, 0, .5, 2, skin, 4L);
    }

    private static SeenEntity fish(int id, double x, double health) {
        return new SeenEntity(id, SeenEntity.BODY, VerminMarks.SILVERFISH, x, 64, 0, .4, .3, null, 1L, health, health);
    }

    private void read() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(head(1, RiftSkins.FLY, 5), head(2, RiftSkins.SPIDER, 9),
                head(3, "ab", 2), fish(4, 3, 8), fish(5, 4, 100), fish(6, 40, 8))));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test
    void onlyVerminAndOnlyWithTheVacuum() {
        read();
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        equip(VerminMarks.VACUUM);
        read();
        assertEquals(3L, values.get(VerminMarks.NEAR).orElseThrow());
        assertEquals(3, shapes().size());
        var first = (Shape.Outline) shapes().getFirst();
        assertEquals(VerminMarks.NEAREST, first.argb());
        assertTrue(game.services().worldShapes().tagged().getFirst().living(), "no look shows them through walls");
        assertEquals(3, first.box().center().x(), .01, "the silverfish is nearest");
        assertTrue(shapes().stream().noneMatch(s -> ((Shape.Outline) s).throughWalls()));
        assertEquals(List.of(VerminMarks.COLOR, VerminMarks.COLOR),
                shapes().stream().skip(1).map(s -> ((Shape.Outline) s).argb()).toList());
        assertEquals(3, values.get(VerminMarks.DISTANCE).orElseThrow(), .5);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(0L, values.get(VerminMarks.NEAR).orElseThrow());
        assertTrue(values.get(VerminMarks.DISTANCE).isEmpty() && shapes().isEmpty());
        area("Infested House");
        read();
        assertEquals(3, shapes().size());
        area("Wyld Woods");
        quiet();
        area("West Village");
        read();
        assertEquals(3, shapes().size());
        game.kernel().settings().set(RiftVermin.OUTLINE, false);
        quiet();
        game.kernel().settings().set(RiftVermin.OUTLINE, true);
        equip("STICK");
        quiet();
        equip(VerminMarks.VACUUM);
        read();
        assertEquals(3, shapes().size());
        hand.clear();
        quiet();
    }

    private void quiet() {
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(VerminMarks.NEAR).isEmpty() && values.get(VerminMarks.DISTANCE).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }
}
