package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.testkit.Walker;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The way out of the Belly, on the ways that come with the mod. */
class MatriarchWaysTest {
    private static final int LINE = 0xB05AA9FF, FAINT = Route.faint(LINE);
    private static final String BELLY = "Belly of the Beast", LAIR = "Matriarch's Lair";
    /** On the ground at three heights of the Belly. */
    private static final Vec3 LOW = new Vec3(-540.5, 12, -881.5), MIDDLE = new Vec3(-552.5, 21, -892.5),
            HIGH = new Vec3(-546.5, 26, -883.5);
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness game;
    private WalkedPaths paths;
    private Subscription learning;
    private Vec3 feet = LOW.add(1, 0, 0);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        area(LAIR);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 mini1A"), GameText.of("⏣ " + name))));
    }

    private void read(Vec3... piles) {
        var entities = new ArrayList<SeenEntity>();
        for (Vec3 p : piles) {
            for (int i = 0; i < 2; i++) entities.add(new SeenEntity((int) p.y() * 2 + i, SeenEntity.HEAD, "HEAVY_PEARL",
                    p.x(), p.y() + 1.2 + i, p.z(), 1, 2, "hash", 1L));
        }
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), entities));
    }

    /** The player stands at the pile that is gone now. */
    private void take(Vec3 pile, Vec3... left) {
        feet = pile.add(1, 0, 0);
        read(left);
        now = now.plusSeconds(1);
        read(left);
    }

    private List<Shape> way() {
        return game.services().worldShapes().tagged().stream().filter(g -> "route".equals(g.category()))
                .flatMap(g -> g.shapes().stream()).toList();
    }

    private static int argb(Shape shape) {
        return shape instanceof Shape.Guide g ? g.argb() : ((Shape.Line) shape).argb();
    }

    private static Vec3 end(Shape shape) {
        return shape instanceof Shape.Guide g ? g.to() : ((Shape.Line) shape).to();
    }

    private void assertUp(List<Shape> way) {
        assertTrue(way.size() > 1, "a line from " + feet);
        double top = Double.NEGATIVE_INFINITY;
        for (Shape piece : way) {
            assertFalse(piece instanceof Shape.Line l && l.throughWalls() || piece instanceof Shape.Guide g && g.throughWalls());
            top = Math.max(top, end(piece).y());
            assertTrue(top - end(piece).y() <= 4, "down again from " + feet);
        }
        if (way.size() < 48) assertEquals(Matriarch.MOUTH, end(way.getLast()));
    }

    private void taken() {
        area(BELLY);
        read(LOW, MIDDLE, HIGH);
        take(LOW, MIDDLE, HIGH);
        take(MIDDLE, HIGH);
        take(HIGH);
    }

    @Test
    void theWayOutFollowsThePilesAndThenThePlayer() {
        read();
        assertEquals(List.of(), way(), "nothing outside the Belly");
        area(BELLY);
        read();
        assertEquals(List.of(), way(), "no pile seen yet");
        read(LOW, MIDDLE, HIGH);
        var beyond = way();
        assertUp(beyond);
        assertTrue(assertInstanceOf(Shape.Line.class, beyond.getFirst()).from().distanceTo(HIGH) < 2, "from the last pile");
        assertTrue(beyond.stream().allMatch(s -> argb(s) >>> 24 <= FAINT >>> 24), "fainter than the way to the next pile");
        take(LOW, MIDDLE, HIGH);
        take(MIDDLE, HIGH);
        read(HIGH.add(.2, .2, 0));
        assertEquals(beyond, way(), "the last pile is the same and only bobs");
        take(HIGH);
        var out = way();
        assertUp(out);
        assertInstanceOf(Shape.Guide.class, out.getFirst());
        assertTrue(out.stream().anyMatch(s -> argb(s) == LINE));
        assertTrue(game.alerts().contains("title Pearls done · exit"));
        for (double jump : new double[] {.5, 1.2, .7, 0}) {
            feet = HIGH.add(1, jump, 0);
            read();
            assertEquals(out, way(), "the same in the air");
        }
        game.ticks(40);
        read();
        assertEquals(out, way());
        area(LAIR);
        assertEquals(List.of(), way());
        read();
        assertEquals(List.of(), way());
    }

    @Test
    void upFromEveryLedgeToTheMouth() {
        taken();
        int steps = 0;
        while (way().size() > 1 && steps++ < 60) {
            assertUp(way());
            feet = end(way().getFirst()).add(0, -.6, 0).distanceTo(feet) > .5 || way().size() < 3
                    ? end(way().getFirst()).add(0, -.6, 0) : end(way().get(1)).add(0, -.6, 0);
            read();
        }
        assertTrue(feet.distanceTo(Matriarch.MOUTH) <= 4, "arrived at " + feet);
        area(BELLY);
        // Spread over the heights and sides of the Belly, as nobody recorded where piles lie.
        for (Vec3 ledge : List.of(new Vec3(-540.5, 12, -888.5), new Vec3(-545.5, 14, -881.5), new Vec3(-547.5, 18, -884.5),
                new Vec3(-534.5, 18, -900.5), new Vec3(-554.5, 19, -886.5), new Vec3(-527.5, 20, -893.5),
                new Vec3(-544.5, 24, -898.5), new Vec3(-532.5, 28, -893.5), LOW, MIDDLE, HIGH)) {
            feet = ledge;
            game.ticks(10);
            read();
            assertUp(way());
        }
    }

    @Test
    void ownGroundUnderThePlayerDoesNotMoveTheWayFromTheLastPile() {
        var player = new Walker(game, LOW);
        area(BELLY);
        player.teleport(LOW.x(), LOW.y(), LOW.z()).walk(LOW.x() + 4, LOW.z()).walk(LOW.x() + 4, LOW.z() - 4);
        feet = player.feet();
        read(LOW, MIDDLE, HIGH);
        assertUp(way());
        assertTrue(end(way().getFirst()).distanceTo(HIGH) < 8);
    }

    @Test
    void waysThatComeLaterReachAPlayerWhoStandsStill() {
        learning.close();
        taken();
        assertEquals(List.of(), way(), "walked paths off: only the words, as before");
        assertEquals(List.of(), game.services().worldShapes().shapes());
        learning = paths.learn(Id.of("test.paths"));
        game.ticks(10);
        read();
        assertUp(way());
        learning.close();
        read();
        assertEquals(List.of(), way());
    }

    @Test
    void routeSettingDeathAndWarp() {
        taken();
        var settings = game.kernel().settings();
        settings.set(Matriarch.ROUTE, false);
        assertEquals(List.of(), way());
        settings.set(Matriarch.ROUTE, true);
        assertUp(way());
        game.accept(new Facts.Chat(GameText.of(" ☠ You burned to death."), false));
        assertEquals(List.of(), way());
        read();
        assertEquals(List.of(), way());
        area(LAIR);
        area(BELLY);
        read(LOW, HIGH);
        assertUp(way());
        game.warp("mini2B", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        read();
        assertEquals(List.of(), way());
        area(BELLY);
        read(LOW);
        assertUp(way());
        game.warp("mini3C", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(List.of(), way());
    }

    @Test
    void aWayBackDownIsNotShown() {
        Vec3 up = new Vec3(0, 20, 0), ledge = new Vec3(3, 23, 0), dip = new Vec3(6, 20, 0), floor = new Vec3(6, 14, 0);
        assertFalse(Matriarch.descends(new Route(List.of(up, ledge, dip, ledge), true, ledge)));
        assertTrue(Matriarch.descends(new Route(List.of(up, floor, ledge), true, ledge)));
        assertFalse(Matriarch.descends(Route.NONE));
    }

    @Test
    void theWayOutStaysBesideALineAskedFor() {
        area(BELLY);
        read(LOW, MIDDLE, HIGH);
        var beyond = way();
        assertUp(beyond);
        var guide = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class).publish(OtherLines.GUIDE);
        guide.set(true);
        read(LOW, MIDDLE, HIGH);
        game.ticks(20);
        assertEquals(beyond, way());
        take(LOW, MIDDLE, HIGH);
        take(MIDDLE, HIGH);
        take(HIGH);
        assertUp(way());
        assertTrue(way().stream().anyMatch(s -> argb(s) == LINE));
    }
}
