package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.widget.Label;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import org.junit.jupiter.api.Test;

/** The motion kit's arithmetic: where things are, how far they overshoot, and that they come to rest. */
class MotionTest {
    private final AnimationClock clock = new AnimationClock();

    /** Lets time pass in frames: one step is at most 100 ms. */
    private void pass(int ms) {
        for (int i = 0; i < ms; i += 10) {
            clock.advanceMillis(10);
        }
    }

    @Test
    void aHeldClockOnlyMovesByHand() {
        clock.advanceTo(0);
        clock.hold(true);
        clock.advanceTo(50_000_000);
        assertEquals(0, clock.now());
        clock.advanceMillis(16);
        assertEquals(16, clock.now());
        clock.hold(false);
        clock.advanceTo(60_000_000);
        assertEquals(26, clock.now(), "goes on from where it stood, without the time it was held");
    }

    @Test
    void aMoverOvershootsByWhatItIsToldAndRestsOnTime() {
        Mover m = new Mover(clock, 0);
        m.to(1, 200, 0.12f);
        float peak = 0;
        for (int ms = 0; ms < 200; ms++) {
            peak = Math.max(peak, m.value());
            clock.advanceMillis(1);
        }
        assertEquals(1.12f, peak, 0.005f);
        assertFalse(m.moving());
        assertEquals(1, m.value());
    }

    @Test
    void withoutOvershootAMoverNeverPassesItsTarget() {
        Mover m = new Mover(clock, 0);
        m.to(10, 110, 0);
        float last = 0;
        while (m.moving()) {
            float v = m.value();
            assertTrue(v >= last && v <= 10, last + " then " + v);
            last = v;
            clock.advanceMillis(3);
        }
        assertTrue(last > 9.8f, "close enough that the end does not show: " + last);
    }

    @Test
    void aMoverReadsTheSameAtAnyFrameRate() {
        AnimationClock slow = new AnimationClock();
        Mover a = new Mover(clock, 0);
        Mover b = new Mover(slow, 0);
        a.to(1, 220, 0.12f);
        b.to(1, 220, 0.12f);
        for (int i = 0; i < 30; i++) {
            clock.advanceMillis(3);
            a.value();
        }
        slow.advanceMillis(45);
        slow.advanceMillis(45);
        assertEquals(b.value(), a.value(), 1e-5f);
    }

    @Test
    void turningAroundMidwayKeepsPlaceAndSpeed() {
        Mover m = new Mover(clock, 0);
        m.to(1, 220, 0.12f);
        clock.advanceMillis(40);
        float value = m.value();
        float speed = m.velocity();
        m.to(0, 220, 0.12f);
        assertEquals(value, m.value(), 1e-4f);
        assertEquals(speed, m.velocity(), 1e-4f);
        clock.advanceMillis(1);
        assertTrue(m.value() > value, "it still carries on a moment, then comes back");
        pass(250);
        assertEquals(0, m.value());
    }

    @Test
    void theSpeedIsTheSlopeOfTheWay() {
        for (float overshoot : new float[] {0, 0.12f}) {
            Mover m = new Mover(clock, 0);
            m.to(5, 200, overshoot);
            clock.advanceMillis(50);
            float before = m.value();
            float speed = m.velocity();
            clock.advanceMillis(0.5);
            assertEquals(speed, (m.value() - before) / 0.5f, Math.abs(speed) * 0.03f + 1e-3f);
            pass(300);
        }
    }

    @Test
    void reducedMotionIsAlwaysThere() {
        clock.setReducedMotion(true);
        Mover m = new Mover(clock, 0);
        m.to(1, 220, 0.12f);
        assertEquals(1, m.value());
        assertFalse(m.moving());
        assertEquals(0, m.velocity());
    }

    @Test
    void theUnitSpringStartsAtZeroPassesOneOnceAndEndsAtOne() {
        assertEquals(0, Motion.spring(0, Motion.SOFT));
        assertEquals(1, Motion.spring(1, Motion.SOFT));
        assertEquals(1, Motion.spring(0.9999f, Motion.SOFT), 0.002f);
        float peak = 0;
        for (int i = 0; i <= 1000; i++) {
            peak = Math.max(peak, Motion.spring(i / 1000f, Motion.SOFT));
        }
        assertTrue(peak > 1.01f && peak < 1.05f, "a soft overshoot: " + peak);
    }

    @Test
    void menusAssembleInOrderAndWithinTheirTime() {
        for (double ms = 0; ms <= Motion.OPEN_MS; ms += 10) {
            for (int i = 0; i < 12; i++) {
                assertTrue(Motion.assemble(ms, i) >= Motion.assemble(ms, i + 1), "part " + i + " at " + ms);
            }
        }
        assertEquals(0, Motion.assemble(0, 0));
        assertTrue(Motion.assemble(40, 0) > 0.5f, "the first part is there almost at once");
        assertEquals(1, Motion.assemble(Motion.OPEN_MS, 500), "a long menu takes no longer than a short one");
        assertTrue(Motion.OPEN_MS <= 250);
    }

    @Test
    void pixelLooksMoveInWholePixels() {
        assertEquals(1, Motion.px(0.6f, true));
        assertEquals(0.5f, Motion.px(0.6f, false));
    }

    @Test
    void aButtonIsDownAtOnceAndSpringsBackPastItsRest() {
        Feel feel = new Feel(clock);
        feel.update(true);
        pass(200);
        assertFalse(feel.update(true));
        assertEquals(-1, feel.offset(false), "raised under the pointer");
        feel.press();
        assertEquals(1, feel.offset(false), "down in the same frame");
        assertTrue(feel.pressed());
        feel.update(true);
        pass(500);
        assertFalse(feel.update(true), "held still: nothing to repaint");
        assertEquals(1, feel.offset(false));
        feel.release();
        assertTrue(feel.update(false));
        float highest = 1;
        for (int i = 0; i < 200; i++) {
            clock.advanceMillis(1);
            feel.update(false);
            highest = Math.min(highest, feel.offset(true));
        }
        assertEquals(0, feel.offset(false));
        assertEquals(0, highest, "in the pixel looks the small overshoot rounds away");
    }

    @Test
    void aQuickTapStillShows() {
        Feel feel = new Feel(clock);
        feel.tap();
        assertTrue(feel.update(false));
        clock.advanceMillis(16);
        feel.update(false);
        assertEquals(1, feel.offset(true), "still down a frame later");
        pass(300);
        feel.update(false);
        pass(300);
        feel.update(false);
        assertEquals(0, feel.offset(true));
    }

    @Test
    void whatIsShownOnDemandArrivesEachTimeItComesBack() {
        Arrival arrival = new Arrival();
        assertEquals(0, arrival.of(clock, 100));
        float last = 0;
        for (int i = 0; i < 10; i++) {
            pass(10);
            float now = arrival.of(clock, 100);
            assertTrue(now > last);
            last = now;
        }
        assertEquals(1, last);
        pass(100);
        assertEquals(1, arrival.of(clock, 100), "a slow frame is not a pause");
        pass(300);
        assertEquals(0, arrival.of(clock, 100));
        clock.setReducedMotion(true);
        assertEquals(1, arrival.of(clock, 100));
    }

    @Test
    void theWheelMovesTheListAtOnceAndItsPictureFollows() {
        Theme theme = Themes.MODERN;
        ScrollList list = new ScrollList(100, 10, i -> new Label("Row " + i));
        UiRoot root = new UiRoot(list, new UiContext(new FixedWidthMeasurer(), theme, clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 200, 100));
        root.render(new RecordingPainter());
        assertTrue(list.onScroll(5, 5, -3));
        assertEquals(30, list.scroll());
        float last = drawnY(root, "Row 5");
        assertEquals(50, last, 6, "still where it was");
        for (int i = 0; i < 40; i++) {
            pass(10);
            float y = drawnY(root, "Row 5");
            assertTrue(y <= last);
            last = y;
        }
        assertEquals(20, last, 6);
        list.scrollTo(0);
        assertEquals(50, drawnY(root, "Row 5"), 6, "what the page itself scrolls does not trail");
    }

    /** Where a row's text ends up on screen: its own place in the list plus the picture's lag. */
    private static float drawnY(UiRoot root, String text) {
        RecordingPainter painter = new RecordingPainter();
        root.render(painter);
        float moved = 0;
        for (String call : painter.calls) {
            if (call.startsWith("transform")) {
                moved += Float.parseFloat(call.split(" ")[1].split(",")[1]);
            } else if (call.startsWith("text " + text + " ")) {
                String[] parts = call.split(" ");
                return moved + Float.parseFloat(parts[parts.length - 2].split(",")[1]);
            }
        }
        throw new AssertionError(text + " in " + painter.calls);
    }

    @Test
    void everyLookHasABlockyFormForOurOwnScreens() {
        assertTrue(Surfaces.blocky(Themes.MODERN));
        assertFalse(Surfaces.pixel(Themes.MODERN), "Overhaul keeps its light and smooth text");
        assertTrue(Surfaces.pixel(Themes.LITE));
        assertFalse(Surfaces.blocky(Themes.VANILLA), "Classic leaves the game's own screens alone");
        Theme own = Themes.blocky(Themes.VANILLA);
        assertTrue(Surfaces.blocky(own));
        assertEquals(Themes.VANILLA.color(ThemeTokens.SURFACE), own.color(ThemeTokens.SURFACE));
        for (String radius : new String[] {"radius", "radius_small", "radius_hud", "radius_large", "radius_toggle"}) {
            for (Theme t : new Theme[] {Themes.MODERN, Themes.LITE, own}) {
                assertEquals(0, t.number(radius, -1), t.id() + " " + radius);
            }
        }
    }
}
