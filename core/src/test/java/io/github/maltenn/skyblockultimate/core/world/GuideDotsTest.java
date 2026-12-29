package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GuideDotsTest {
    private static final GuideDots.Floor FLAT = (x, y, z) -> y;
    private final GuideDots dots = new GuideDots();

    private static Route way(double from, int to, Ground ground) {
        var points = new ArrayList<Vec3>();
        for (int x = (int) Math.ceil(from); x <= to; x++) points.add(new Vec3(x, 70, 0));
        return new Route(points, true, new Vec3(to + 2, 70, 0), java.util.Collections.nCopies(points.size(), ground));
    }

    private void lay(Route way) {
        List<Shape> lines = way.lines(-1, false);
        dots.lay(lines, 0, lines.size() - 1, Route.LIFT, true, FLAT);
    }

    @Test
    void oneDotForEveryBlockOnTheGround() {
        lay(way(0, 20, Ground.WALKED));
        assertEquals(20, dots.count());
        for (int i = 0; i < dots.count(); i++) {
            assertEquals(i + 1, dots.x(i), 1e-9);
            assertEquals(70, dots.y(i), 1e-9);
            assertFalse(dots.hollow(i));
        }
        assertEquals(1, dots.strength(10), 1e-9);
        assertEquals(.5, dots.strength(17), 1e-9);
        assertEquals(.5, dots.strength(19), 1e-9);
    }

    @Test
    void groundTheModBringsIsHollow() {
        lay(way(0, 6, Ground.MAPPED));
        assertEquals(6, dots.count());
        assertTrue(dots.hollow(0));
        assertEquals(1, dots.strength(0), 1e-9);
    }

    /** The step under the player gets shorter; what lies ahead must not slide along with them. */
    @Test
    void dotsLieStillWhileThePlayerWalks() {
        for (double at = 0; at < 9; at += .13) {
            List<Shape> lines = List.of(new Shape.Line(new Vec3(at, 70.6, 0), new Vec3(12, 70.6, 0), -1, false, Ground.WALKED));
            dots.lay(lines, 0, 1, Route.LIFT, false, FLAT);
            assertTrue(dots.count() >= 2, "at " + at);
            for (int i = 0; i < dots.count(); i++) {
                assertEquals(Math.rint(dots.x(i)), dots.x(i), 1e-9);
                assertTrue(dots.x(i) > at);
            }
            assertEquals(12, dots.x(dots.count() - 1), 1e-9);
        }
    }

    @Test
    void neverTwoOnTopOfEachOther() {
        var lines = new ArrayList<Shape>();
        for (double x = 0; x < 10; x += .2) lines.add(new Shape.Line(new Vec3(x, 70.6, 0), new Vec3(x + .2, 70.6, 0), -1, false, Ground.WALKED));
        dots.lay(lines, 0, lines.size(), Route.LIFT, false, FLAT);
        assertTrue(dots.count() >= 10 && dots.count() <= 20, "" + dots.count());
        for (int i = 1; i < dots.count(); i++) assertTrue(dots.x(i) - dots.x(i - 1) >= .5 - 1e-9);
    }

    @Test
    void theStretchToTheWayIsCountedFromTheWay() {
        dots.lead(new Vec3(0.3, 70, 0), new Vec3(5, 70.6, 0), Route.LIFT, false, FLAT);
        assertEquals(4, dots.count());
        assertEquals(5, dots.x(dots.count() - 1), 1e-9);
        assertEquals(2, dots.x(0), 1e-9);
        dots.lead(new Vec3(5, 70, 0), new Vec3(5, 70.6, 0), Route.LIFT, false, FLAT);
        assertEquals(0, dots.count());
    }

    @Test
    void aStairIsAStairAndNotASlope() {
        List<Shape> up = List.of(new Shape.Line(new Vec3(0, 70.6, 0), new Vec3(3, 71.6, 0), -1, false, Ground.WALKED));
        dots.lay(up, 0, 1, Route.LIFT, false, FLAT);
        for (int i = 0; i < dots.count(); i++) assertTrue(Math.abs(dots.y(i) - Math.rint(dots.y(i))) < 1e-9);
    }

    /** Up a ladder: one dot a block, in the air, and not all at the two ends. */
    @Test
    void aClimbHasADotForEveryBlock() {
        List<Shape> up = List.of(new Shape.Line(new Vec3(0, 70.6, 0), new Vec3(1, 70.6, 0), -1, false, Ground.MAPPED),
                new Shape.Line(new Vec3(1, 70.6, 0), new Vec3(1, 74.6, 0), -1, false, Ground.MAPPED),
                new Shape.Line(new Vec3(1, 74.6, 0), new Vec3(2, 74.6, 0), -1, false, Ground.MAPPED));
        dots.lay(up, 0, 3, Route.LIFT, false, (x, y, z) -> 70);
        assertEquals(6, dots.count());
        for (int i = 1; i < 5; i++) {
            assertEquals(70 + i, dots.y(i), 1e-9);
            assertTrue(dots.climb(i));
        }
        assertFalse(dots.climb(0));
        assertFalse(dots.climb(5));
    }

    /** The player's own way up a ladder comes in short pieces, each a little over a block. */
    @Test
    void aClimbInShortPiecesIsOneToo() {
        var up = new ArrayList<Shape>();
        for (int i = 0; i < 5; i++) {
            up.add(new Shape.Line(new Vec3(1, 70.6 + 1.2 * i, 0), new Vec3(1, 71.8 + 1.2 * i, 0), -1, false, Ground.WALKED));
        }
        dots.lay(up, 0, 5, Route.LIFT, false, (x, y, z) -> 70);
        assertEquals(6, dots.count(), 1);
        for (int i = 0; i < dots.count(); i++) assertTrue(dots.climb(i));
        assertEquals(76, dots.y(dots.count() - 1), 1e-9);
    }

    /** A long slope is one step: its dots ask for the ground at their own height, not at that of its ends. */
    @Test
    void aLongSlopeIsNoClimb() {
        List<Shape> up = List.of(new Shape.Line(new Vec3(0, 70.6, 0), new Vec3(4, 74.6, 0), -1, false, Ground.MAPPED));
        dots.lay(up, 0, 1, Route.LIFT, false, FLAT);
        for (int i = 0; i < dots.count(); i++) {
            assertFalse(dots.climb(i));
            assertEquals(70 + dots.x(i), dots.y(i), 1e-9);
        }
    }

    @Test
    void asALineOnlyModGroundIsDashed() {
        var walked = new Shape.Line(new Vec3(0, 70, 0), new Vec3(1, 70, 0), -1, false, Ground.WALKED);
        assertSame(walked, GuideDots.dash(walked));
        var mapped = GuideDots.dash(new Shape.Line(new Vec3(0, 70, 0), new Vec3(1, 70, 0), -1, false, Ground.MAPPED));
        assertEquals(.2, mapped.from().x(), 1e-9);
        assertEquals(.8, mapped.to().x(), 1e-9);
        var piece = GuideDots.dash(new Shape.Line(new Vec3(0, 70, 0), new Vec3(2, 70, 0), -1, false, Ground.MAPPED));
        assertEquals(1.5, piece.from().distanceTo(piece.to()), 1e-9);
        assertFalse(GuideDots.step(new Shape.Line(new Vec3(0, 70, 0), new Vec3(1, 70, 0), -1, false, Ground.LEAP)));
        assertFalse(GuideDots.step(new Shape.Line(new Vec3(0, 70, 0), new Vec3(1, 70, 0), -1, false)));
        assertTrue(GuideDots.step(walked));
    }
}
