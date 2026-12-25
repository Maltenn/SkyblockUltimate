package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GoldenFishMarkTest {
    private static final String SPAWN = "You spot a Golden Fish surface from beneath the lava!";
    private static final String HOOK = "The Golden Fish escapes your hook but looks weakened.";
    private static final String WEAK = "The Golden Fish is weak!";
    private static final String GONE = "The Golden Fish swims back beneath the lava...";
    private static final String CATCH = "TROPHY FISH! You caught a Golden Fish BRONZE.";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("fishing.golden_fish"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "crimson_isle", null));
    }

    private void chat(String message) {
        game.accept(new Facts.Chat(GameText.of(message), false));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private static Facts.SeenEntity head(int id, String skin, double x, long age) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.HEAD, "texture:" + skin, x, 60, 0, .5, 2, skin, age);
    }

    private void heads(Facts.SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Shape> marks() {
        return game.services().worldShapes().shapes();
    }

    private String label() {
        return marks().isEmpty() ? "" : ((Shape.Label) marks().getFirst()).text();
    }

    /** One fish that surfaces next to an old head and leaves again. */
    private void surface(int id) {
        chat(SPAWN);
        advance(2);
        heads(head(90, "old", 3, 9000), head(id, "fish", 8, 30));
        assertEquals("Golden Fish · 0/3 hooks · 58s left", label());
        chat(GONE);
        assertTrue(marks().isEmpty());
        heads(head(90, "old", 3, 9000));
    }

    @Test
    void marksTheFishAndLearnsItsSkin() {
        assertFalse(game.session().mobs().wanted());
        game.kernel().services().get(Values.class).publish(SkyblockValues.BOBBER_LIQUID).set("lava");
        assertFalse(game.session().mobs().wanted());
        surface(1);
        assertEquals("fish|1", game.kernel().settings().get(FishMark.SKIN));
        advance(1);
        assertFalse(game.session().mobs().wanted());
        surface(2);
        assertEquals("fish|2", game.kernel().settings().get(FishMark.SKIN));
        chat(SPAWN);
        var other = head(4, "pet", 4, 5);
        heads(other, head(3, "fish", 8, 1));
        var shape = (Shape.Label) marks().getFirst();
        assertEquals(new Vec3(8, 62.5, 0), shape.position());
        assertFalse(shape.throughWalls());
        chat(HOOK);
        assertEquals("Golden Fish · 1/3 hooks · 1m 0s left", label());
        chat(WEAK);
        assertEquals("Reel in! · 1m 0s left", label());
        heads(other);
        assertTrue(marks().isEmpty());
        heads(other, head(3, "fish", 9, 60));
        assertEquals("Reel in! · 1m 0s left", label());
        game.kernel().settings().set(GoldenFish.MARK, false);
        assertTrue(marks().isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void severalNewHeadsAreNotGuessed() {
        chat(SPAWN);
        advance(2);
        heads(head(1, "fish", 8, 30), head(2, "pet", 4, 30));
        assertTrue(marks().isEmpty());
        advance(9);
        heads(head(1, "fish", 8, 30));
        assertTrue(marks().isEmpty());
        chat(CATCH);
        heads();
        assertEquals("", game.kernel().settings().get(FishMark.SKIN));
    }

    @Test
    void thePublishedSkinIsFoundInACrowdOnTheFirstFish() {
        chat(SPAWN);
        heads(head(1, "pet", 3, 5), head(2, FishMark.PUBLISHED, 8, 1), head(3, "other", 4, 5));
        assertEquals(new Vec3(8, 62.5, 0), ((Shape.Label) marks().getFirst()).position());
    }

    @Test
    void aGuessGivesWayToThePublishedSkin() {
        chat(SPAWN);
        advance(2);
        heads(head(1, "pet", 3, 5));
        assertEquals(new Vec3(3, 62.5, 0), ((Shape.Label) marks().getFirst()).position());
        heads(head(1, "pet", 3, 20), head(2, FishMark.PUBLISHED, 8, 1));
        assertEquals(new Vec3(8, 62.5, 0), ((Shape.Label) marks().getFirst()).position());
    }
}
