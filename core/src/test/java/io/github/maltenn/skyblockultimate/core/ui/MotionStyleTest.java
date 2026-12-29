package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The arithmetic of the motion styles: from nothing to exactly at rest, bounded, and within a third of a second. */
class MotionStyleTest {
    private static final float[] TIMES = times();

    private static float[] times() {
        float[] all = new float[201];
        for (int i = 0; i < all.length; i++) {
            all[i] = i / 200f;
        }
        return all;
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void startsAtNothingAndRestsExactly(MotionStyle style) {
        for (Easing calm : new Easing[] {Easing.EASE_OUT, HudRuntime.ENTER}) {
            assertEquals(0, style.way(0, calm), 1e-4);
            assertEquals(1, style.way(1, calm), 1e-4);
            assertEquals(1, style.way(1.5f, calm), 1e-4);
        }
        assertEquals(0, style.way(0));
        assertEquals(1, style.way(1));
        assertEquals(1, style.solid(1, Easing.EASE_OUT));
        assertEquals(1, style.unroll(1));
        for (int side = -1; side <= 1; side++) {
            assertEquals(0, style.x(1, Motion.SLIDE_PANEL, side), 0);
            assertEquals(0, style.y(1, Motion.SLIDE_PANEL, side), 0);
            assertEquals(0, style.cardX(0, side), 0);
            assertEquals(0, style.cardY(0, side, false), 0);
        }
        assertEquals(0, style.menuX(1), 0);
        assertEquals(0, style.menuY(1), 0);
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void neverJumpsOrPassesItsRestByMuch(MotionStyle style) {
        float before = 0;
        float beforeUnroll = 0;
        for (float t : TIMES) {
            float way = style.way(t);
            float unroll = style.unroll(t);
            assertTrue(way >= 0 && way <= 1 + MotionStyle.MOST, style + " at " + t + ": " + way);
            assertTrue(unroll >= 0 && unroll <= 1 + MotionStyle.MOST, style + " unrolls at " + t + ": " + unroll);
            assertTrue(Math.abs(way - before) < 0.06f, style + " jumps at " + t);
            assertTrue(Math.abs(unroll - beforeUnroll) < 0.08f, style + " unrolls with a jump at " + t);
            float solid = style.solid(t, Easing.EASE_OUT);
            assertTrue(solid >= 0 && solid <= 1);
            // A menu the server opens again on every click is only ever nudged.
            assertTrue(Math.abs(style.menuX(way)) <= Motion.SLIDE_MENU && Math.abs(style.menuY(way)) <= Motion.SLIDE_MENU);
            before = way;
            beforeUnroll = unroll;
        }
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void takesAShortTime(MotionStyle style) {
        for (double calm : new double[] {Motion.HOVER_MS, Motion.POP_MS, Motion.PAGE_MS, Motion.CARD_MS, Motion.SWITCH_MS,
                Motion.OPEN_MS}) {
            double ms = style.ms(calm);
            assertTrue(ms >= MotionStyle.LEAST_MS && ms <= MotionStyle.MOST_MS, style + ": " + ms);
        }
        assertEquals(0, style.ms(0));
        double whole = style.ms(Motion.OPEN_MS);
        for (int i = 0; i < 20; i++) {
            assertEquals(0, style.part(0, i), 1e-6);
            assertEquals(1, style.part(whole, i), 1e-6);
        }
    }

    @Test
    void theSlideIsExactlyTheOldMotion() {
        MotionStyle slide = MotionStyle.SLIDE;
        for (float t : TIMES) {
            assertEquals(HudRuntime.ENTER.apply(t), slide.way(t, HudRuntime.ENTER));
            float way = slide.way(t);
            assertEquals(Motion.slide(way, Motion.SLIDE_PANEL, false), Motion.px(slide.x(way, Motion.SLIDE_PANEL, -1), false), 0.26);
            assertEquals((way - 1) * Motion.SLIDE_MENU, slide.menuX(way), 1e-5);
            for (int i = 0; i < 12; i++) {
                double elapsed = t * Motion.OPEN_MS;
                assertEquals(Motion.assemble(elapsed, i), slide.way(slide.part(elapsed, i)), 1e-5);
            }
        }
        assertEquals(137, slide.ms(137));
        assertEquals(0.12f, slide.overshoot(0.12f));
    }

    @Test
    void theStylesAreFarApart() {
        for (MotionStyle a : MotionStyle.values()) {
            for (MotionStyle b : MotionStyle.values()) {
                if (a == b || a.uncovers() || b.uncovers()) {
                    continue; // those are uncovered: Snap from the middle, Page from its edge
                }
                float most = 0;
                for (float t : TIMES) {
                    float dx = a.x(a.way(t), 28, -1) - b.x(b.way(t), 28, -1);
                    float dy = a.y(a.way(t), 28, 0) - b.y(b.way(t), 28, 0);
                    most = Math.max(most, Math.abs(dx) + Math.abs(dy));
                }
                assertTrue(most > 8, a + " and " + b);
            }
        }
    }

    @Test
    void springSwingsAndDropLands() {
        float highest = 0;
        for (float t : TIMES) {
            highest = Math.max(highest, MotionStyle.SPRING.way(t));
            assertTrue(MotionStyle.DROP.way(t) <= 1, "it never goes through the floor");
        }
        assertTrue(highest > 1.1f);
        assertEquals(1, MotionStyle.DROP.way(0.62f), 0.01);
        assertTrue(MotionStyle.DROP.way(0.81f) < 0.9f, "it bounces");
        assertTrue(MotionStyle.DROP.part(60, 9) > MotionStyle.DROP.part(60, 1), "the lowest part lands first");
    }

    @Test
    void idsAreReadBack() {
        var ids = new HashSet<String>();
        for (MotionStyle style : MotionStyle.values()) {
            assertSame(style, MotionStyle.of(style.id()));
            ids.add(style.id());
        }
        assertEquals(MotionStyle.values().length, ids.size());
        assertSame(MotionStyle.SLIDE, MotionStyle.of("from a later version"));
        assertSame(MotionStyle.SLIDE, MotionStyle.of(null));
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void aSwitchRestsInEveryStyle(MotionStyle style) {
        var clock = new AnimationClock();
        clock.setStyle(style);
        var knob = new Mover(clock, 0);
        knob.to(1, Motion.SWITCH_MS, Motion.SNAP);
        float most = 0;
        for (int i = 0; i < 40; i++) {
            clock.advanceMillis(10);
            most = Math.max(most, knob.value());
        }
        assertEquals(1, knob.value());
        assertTrue(!knob.moving());
        assertTrue(most <= 1 + MotionStyle.MOST + 0.2f);
        if (style == MotionStyle.SNAP || style == MotionStyle.PAGE) {
            assertTrue(most <= 1.001f);
        }
        clock.setReducedMotion(true);
        knob.to(0, Motion.SWITCH_MS, Motion.SNAP);
        assertEquals(0, knob.value());
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void anEntranceClosesWhatItOpens(MotionStyle style) {
        var area = new Rect(10, 20, 200, 120);
        var entrance = new Entrance();
        for (float t : TIMES) {
            var painter = new RecordingPainter();
            entrance.open(painter, style, t, Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, area, false);
            entrance.end(painter, Themes.MODERN);
            entrance.part(painter, style, t, Motion.SLIDE_PART, -1, area, false);
            entrance.end(painter, Themes.MODERN);
            entrance.leave(painter, style, t, Motion.SLIDE_PANEL, -1, area, false);
            entrance.end(painter, Themes.MODERN);
            long opened = painter.calls.stream().filter(c -> c.startsWith("push")).count();
            long closed = painter.calls.stream().filter(c -> c.startsWith("pop")).count();
            assertEquals(opened, closed);
        }
        var rest = new RecordingPainter();
        entrance.open(rest, style, 1, Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, area, false);
        entrance.end(rest, Themes.MODERN);
        assertTrue(rest.calls.isEmpty(), "nothing is left of it at rest");
        assertEquals(1, entrance.solid());
        entrance.leave(rest, style, 1, Motion.SLIDE_PANEL, -1, area, false);
        assertEquals(0, entrance.solid());
        entrance.end(rest, Themes.MODERN);
        assertNotEquals(0, rest.calls.size());
    }
}
