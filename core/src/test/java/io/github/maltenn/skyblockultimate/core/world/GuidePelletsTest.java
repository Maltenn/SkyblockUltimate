package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GuidePelletsTest {
    private static final GuideDots.Floor FLAT = (x, y, z) -> y;
    private final GuidePellets trail = new GuidePellets();
    private final GuideDots lead = new GuideDots();
    private double ms = 1000;

    /** The way from this block on, laid anew as the renderer does whenever it changes. */
    private static GuideDots way(int from, int to, Ground ground) {
        List<Shape> steps = new ArrayList<>();
        for (int x = from; x < to; x++) {
            steps.add(new Shape.Line(new Vec3(x, 70 + Route.LIFT, 0), new Vec3(x + 1, 70 + Route.LIFT, 0), -1, false, ground));
        }
        var dots = new GuideDots();
        dots.lay(steps, 0, steps.size(), Route.LIFT, true, FLAT);
        return dots;
    }

    /** One frame with the player at x, beside the line, on a way that begins at the next block. */
    private int frame(double x, double beside, int to) {
        ms += 16;
        var feet = new Vec3(x, 70, beside);
        int first = (int) Math.floor(x) + 1;
        if (first < to) {
            var begin = new Vec3(first, 70 + Route.LIFT, 0);
            lead.lead(feet, begin, Route.LIFT, false, FLAT);
            trail.offer(way(first, to, Ground.WALKED), -1, false);
            trail.lead(lead, begin, -1, false);
        }
        return trail.finish(feet, ms);
    }

    @Test
    void walkingPicksUpEveryDotOnce() {
        assertEquals(0, frame(0, 0, 30));
        int laid = trail.pellets().size();
        assertTrue(laid >= 12 && laid <= 15, "" + laid);
        int picked = 0;
        for (double x = 0; x < 30; x += .1) picked += frame(x, 0, 30);
        assertEquals(laid, picked, 1);
        assertTrue(trail.pellets().size() <= 1);
    }

    @Test
    void walkingBesideTheLineCountsToo() {
        frame(0, 1.8, 30);
        int laid = trail.pellets().size(), picked = 0;
        for (double x = 0; x < 30; x += .1) picked += frame(x, 1.8, 30);
        assertEquals(laid, picked, 2);
    }

    @Test
    void dotsKeepTheirPlacesWhileTheWayChangesBehindThem() {
        frame(0, 0, 30);
        var far = trail.pellets().stream().filter(p -> p.x() > 15).toList();
        for (double x = 0; x < 12; x += .1) frame(x, 0, 30);
        assertTrue(trail.pellets().containsAll(far));
        assertEquals(far.size(), trail.pellets().stream().filter(p -> p.x() > 15).count());
    }

    @Test
    void standingAndGoingBackPicksUpNothingTwice() {
        for (int i = 0; i < 100; i++) assertEquals(0, frame(0, 0, 30));
        int picked = 0;
        for (double x = 0; x < 10; x += .1) picked += frame(x, 0, 30);
        assertTrue(picked >= 3);
        int again = 0;
        for (double x = 10; x > 0; x -= .1) again += frame(x, 0, 30);
        for (double x = 0; x < 9; x += .1) again += frame(x, 0, 30);
        assertEquals(0, again, 1);
    }

    @Test
    void anotherWayTakesTheOldDotsAwayUnpicked() {
        frame(0, 0, 30);
        ms += 16;
        assertEquals(0, trail.finish(new Vec3(0, 70, 0), ms), 1);
        assertTrue(trail.pellets().isEmpty());
        ms += 1000;
        trail.finish(new Vec3(0, 70, 0), ms);
        assertTrue(trail.idle());
    }

    @Test
    void aClimbHasThemOneAboveTheOther() {
        var dots = new GuideDots();
        dots.lay(List.of(new Shape.Line(new Vec3(5, 70.6, 0), new Vec3(5, 82.6, 0), -1, false, Ground.WALKED)), 0, 1, Route.LIFT, false, FLAT);
        trail.offer(dots, -1, false);
        trail.finish(new Vec3(0, 70, 0), ms);
        assertEquals(6, trail.pellets().size());
        dots.lay(List.of(new Shape.Line(new Vec3(5, 73.6, 0), new Vec3(5, 82.6, 0), -1, false, Ground.WALKED)), 0, 1, Route.LIFT, false, FLAT);
        trail.offer(dots, -1, false);
        trail.finish(new Vec3(5, 73, 0), ms + 16);
        assertTrue(trail.pellets().stream().allMatch(p -> p.y() > 74));
    }

    @Test
    void theNotesRiseFallAndRest() {
        var notes = new TrailNotes();
        assertEquals(1, notes.pitch(0), 1e-6);
        assertEquals(0, notes.pitch(20), 1e-6);
        assertTrue(notes.pitch(400) > 1);
        for (int i = 2; i < 100; i++) {
            float pitch = notes.pitch(i * 400);
            assertTrue(pitch >= 1 && pitch <= 2);
        }
        assertEquals(1, notes.pitch(60_000), 1e-6);
    }
}
