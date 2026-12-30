package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.StarredMobs.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

/** Heads on the floor through the whole Starred mobs feature. Not taken from a recording. */
class SleepingFelsTest {
    private static final int FEL_COLOUR = 0xffbb9af7;

    private long now = 1_000_000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.starred"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(StarredMobs.MARK, "name");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        for (String key : List.of("dungeon.starred_killed", "dungeon.miniboss_seen")) {
            game.services().triggers().listen(Id.of(key), events::add);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        sidebar(10);
    }

    private void sidebar(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
        game.ticks(5);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void scan(SeenEntity... rows) {
        now += 200;
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private static SeenEntity head(int id, double x, String skin) {
        // A marker stand has no size, and its feet are in the floor.
        return new SeenEntity(id, SeenEntity.HEAD, "texture:" + skin, x, 62.6, 0, 0, 0, skin, 5L);
    }

    private static SeenEntity head(int id, double x) {
        return head(id, x, SleepingFels.SKIN);
    }

    private static SeenEntity body(int id, double x) {
        return new SeenEntity(id, SeenEntity.MOB, "", x, 64, 0, .6, 2.9);
    }

    private static SeenEntity tag(int id, double x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, "✯ Fel 450k❤", x, 67, 0, 0, 0);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private List<String> labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance)
                .map(shape -> ((Shape.Label) shape).text()).sorted().toList();
    }

    @Test
    void markedInSightOnly() {
        scan(head(1, 5));
        assertEquals(2, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        assertEquals(FEL_COLOUR, outline.argb());
        // The head of a full-size stand and of a small one.
        assertTrue(outline.box().contains(new Vec3(5, 62.6 + 1.7, 0)));
        assertTrue(outline.box().contains(new Vec3(5, 62.6 + .9, 0)));
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertEquals("Fel · asleep", label.text());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
    }

    @Test
    void outOfRange() {
        scan(head(1, 30));
        assertTrue(shapes().isEmpty());
        settings.set(RANGE, 40L);
        assertEquals(List.of("Fel · asleep"), labels());
    }

    @Test
    void otherSkins() {
        scan(head(1, 5, "eb07594e2df273921a77c101d0bfdfa1115abed5b9b2029eb496ceba9bdbb4b3"));
        assertTrue(shapes().isEmpty());
    }

    @Test
    void switchesAndColour() {
        scan(head(1, 5));
        settings.set(COLOR_FEL, "112233");
        assertEquals(0xff112233, ((Shape.Outline) shapes().getFirst()).argb());
        settings.set(MARK, "outline");
        assertEquals(1, shapes().size());
        settings.set(OUTLINE, false);
        assertTrue(shapes().isEmpty());
        settings.set(MARK, "name");
        assertEquals(List.of("Fel · asleep"), labels());
        settings.set(FELS, false);
        assertTrue(shapes().isEmpty());
        scan(head(1, 5));
        assertTrue(shapes().isEmpty());
        settings.set(FELS, true);
        assertEquals(List.of("Fel · asleep"), labels());
    }

    @Test
    void wakesInOneRead() {
        scan(head(1, 5));
        scan(body(2, 5.5), tag(3, 5.5));
        assertEquals(List.of("Fel · 450k HP"), labels());
        assertEquals(2, shapes().size());
    }

    @Test
    void wakesWithoutGap() {
        scan(head(1, 5));
        scan();
        assertEquals(List.of("Fel"), labels());
        // The body comes before its name, some steps away.
        scan(body(2, 8));
        assertEquals(List.of("Fel"), labels());
        scan(body(2, 8), tag(3, 8));
        assertEquals(List.of("Fel · 450k HP"), labels());
        assertEquals(2, shapes().size());
    }

    @Test
    void headThatStaysAWhileIsNotMarkedTwice() {
        scan(head(1, 5));
        scan(head(1, 5), body(2, 5), tag(3, 5));
        assertEquals(List.of("Fel · 450k HP"), labels());
        scan(head(1, 5), body(2, 12), tag(3, 12));
        assertEquals(List.of("Fel · 450k HP"), labels());
        scan(body(2, 12), tag(3, 12));
        assertEquals(List.of("Fel · 450k HP"), labels());
    }

    @Test
    void nameWithoutBodyKeepsTheHeadMarked() {
        scan(head(1, 5), tag(3, 5));
        assertEquals(List.of("Fel · asleep"), labels());
    }

    @Test
    void headThatIsGoneIsForgotten() {
        scan(head(1, 5));
        for (int i = 0; i < 4; i++) scan();
        assertEquals(List.of("Fel"), labels());
        scan();
        assertTrue(shapes().isEmpty());
    }

    @Test
    void severalAtOnce() {
        scan(head(1, 5), head(4, 6.5), head(5, -9));
        assertEquals(List.of("Fel · asleep", "Fel · asleep", "Fel · asleep"), labels());
        // The first one wakes and has come closer to its neighbour by the time it shows.
        scan(head(4, 6.5), head(5, -9), body(2, 6.4), tag(3, 6.4));
        assertEquals(List.of("Fel · 450k HP", "Fel · asleep", "Fel · asleep"), labels());
        // Walking past a sleeper changes nothing.
        scan(head(4, 6.5), head(5, -9), body(2, -9), tag(3, -9));
        assertEquals(List.of("Fel · 450k HP", "Fel · asleep", "Fel · asleep"), labels());
    }

    @Test
    void noStarNoAlertNoCard() {
        scan();
        var card = values.get(CARD);
        scan(head(1, 5), head(4, 7));
        assertEquals(card, values.get(CARD));
        assertEquals(0L, values.get(STARRED_NEAR).orElseThrow());
        assertFalse(values.get(STARRED_LAST).orElseThrow());
        assertTrue(values.get(MINIBOSS_NEAR).isEmpty());
        scan();
        scan();
        assertEquals(0L, values.get(STARRED_KILLS).orElseThrow());
        assertEquals(0L, values.get(MINIBOSS_KILLS).orElseThrow());
        assertEquals(List.of(), events);
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.said());
    }

    @Test
    void newRunForgetsHeads() {
        scan(head(1, 5));
        sidebar(1);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void warpAndOtherIslands() {
        scan(head(1, 5));
        game.warp("m78CK", "dungeon", "Apple", "00000000-0000-4000-8000-000000000001");
        game.ticks(5);
        assertTrue(shapes().isEmpty());
        sidebar(5);
        scan(head(1, 5));
        assertEquals(List.of("Fel · asleep"), labels());
        game.warp("mini1", "hub", "Apple", "00000000-0000-4000-8000-000000000001");
        game.ticks(5);
        scan(head(1, 5));
        assertTrue(shapes().isEmpty());
    }
}
