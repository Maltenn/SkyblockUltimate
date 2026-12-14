package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Spring;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import org.junit.jupiter.api.Test;

class AnimationTest {
    @Test
    void easingsStartAtZeroAndEndAtOne() {
        for (Easing e : new Easing[] {Easing.LINEAR, Easing.EASE_IN, Easing.EASE_OUT, Easing.EASE_IN_OUT,
                Easing.EXPO_OUT, Easing.cubicBezier(0.25f, 0.1f, 0.25f, 1f)}) {
            assertEquals(0, e.apply(0), 1e-3);
            assertEquals(1, e.apply(1), 1e-3);
        }
        // cubic-bezier(0,0,1,1) is linear
        assertEquals(0.3f, Easing.cubicBezier(0, 0, 1, 1).apply(0.3f), 1e-3);
    }

    @Test
    void clockClampsLagSpikes() {
        AnimationClock clock = new AnimationClock();
        clock.advanceTo(0);
        clock.advanceTo(5_000_000_000L);
        assertEquals(AnimationClock.MAX_STEP_MS, clock.now(), 1e-9);
    }

    @Test
    void tweenRetargetsFromWhereItIs() {
        AnimationClock clock = new AnimationClock();
        Tween t = new Tween(clock, 0);
        t.animateTo(100, 100, Easing.LINEAR);
        clock.advanceMillis(50);
        assertEquals(50, t.value(), 1e-3);
        t.animateTo(0, 100, Easing.LINEAR);
        assertEquals(50, t.value(), 1e-3);
        clock.advanceMillis(50);
        assertEquals(25, t.value(), 1e-3);
        clock.advanceMillis(60);
        assertTrue(t.isDone());
        assertEquals(0, t.value());
    }

    @Test
    void reducedMotionFinishesAtOnce() {
        AnimationClock clock = new AnimationClock();
        clock.setReducedMotion(true);
        Tween t = new Tween(clock, 0);
        t.animateTo(10, 1000, Easing.EASE_OUT);
        assertEquals(10, t.value());
        Spring s = Spring.critical(0);
        s.setTarget(5);
        s.step(0.001f, true);
        assertEquals(5, s.position());
    }

    @Test
    void criticalSpringArrivesWithoutOvershootAndKeepsSpeedOnRetarget() {
        Spring s = Spring.critical(0);
        s.setTarget(100);
        float max = 0;
        for (int i = 0; i < 120; i++) {
            s.step(1 / 60f, false);
            max = Math.max(max, s.position());
        }
        assertTrue(max <= 100.01f, "overshoot " + max);
        assertTrue(s.atRest());
        assertEquals(100, s.position());

        s.setTarget(0);
        s.step(1 / 60f, false);
        float speed = s.velocity();
        s.setTarget(-50);
        assertEquals(speed, s.velocity());
    }
}
