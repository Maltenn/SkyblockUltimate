package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.SpadeTrailTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpadeGuessTest {
    private final SpadeCurve.Fit target = new SpadeCurve.Fit(0, 71, 60);
    private final SpadeGuess guess = new SpadeGuess(target, 0, 2, 0);

    @Test
    void continuousScan() {
        Vec3 near = target.top().add(28, 0, 0);
        assertNull(guess.disprove(near, 0, 100));
        assertNull(guess.disprove(P, 0, 2800));
        assertNull(guess.disprove(near, 0, 2900));
        assertNull(guess.disprove(near, -1, 5800));
        assertNull(guess.disprove(near, 5900, 5900));
        assertNull(guess.disprove(near, 5900, 8899));
        assertEquals("disproven", guess.disprove(near, 5900, 8900));
    }

    @Test
    void answers() {
        assertNull(guess.expire(599999));
        assertEquals("expired", guess.expire(600000));
        assertNull(guess.dug(P));
        assertEquals("dug", guess.dug(target.top().add(0, 4, 0)));
        assertEquals("found", guess.confirm(List.of(new BurrowTracker.Burrow("a", 0, 71, 63,
                BurrowKind.UNKNOWN, target.top().add(0, 0, 3), 0, 0))));
    }

    @Test
    void aRoughGuessIsAnsweredByTheBurrowOnTheWay() {
        var rough = new SpadeGuess(target, 2, 2, 1000);
        assertEquals("found", rough.confirm(List.of(at(5, 0))));
        assertNull(rough.confirm(List.of(at(6, 0))), "known before the cast, so it is another one");
        assertEquals("found", rough.confirm(List.of(at(40, 2000))));
        assertNull(rough.confirm(List.of(at(51, 2000))));
        assertNull(guess.confirm(List.of(at(4, 2000))), "a settled guess names its block");
    }

    private BurrowTracker.Burrow at(int off, long first) {
        return new BurrowTracker.Burrow("a", off, 71, 60, BurrowKind.UNKNOWN, target.top().add(off, 0, 0), first, first);
    }

    @Test
    void ambiguityCorrectionAndSettlement() {
        var cast = new SpadeTrailTest().trail;
        var wrong = new SpadeCurve.Fit(1, 71, 60);
        var points = SpadeCurveTest.sample(new SpadeCurve(P, LOOK), target.top(), 6);
        assertTrue(cast.accept(point(P, 0)));
        assertTrue(cast.accept(point(points.get(1), 100)));
        assertNull(cast.place(List.of(wrong, target)));
        assertEquals(wrong.top(), cast.place(List.of(wrong)).stop.centre());
        assertTrue(cast.accept(point(points.get(2), 200)));
        var corrected = cast.predict();
        assertEquals(target.top(), corrected.stop.centre());
        assertFalse(corrected.settled());
        for (int i = 3; i < points.size(); i++) {
            assertTrue(cast.accept(point(points.get(i), 100 * i)));
            assertNull(cast.predict());
        }
        assertTrue(corrected.settled());
    }
}
