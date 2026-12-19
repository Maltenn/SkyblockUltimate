package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.anim.AmbientClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The round 2 shading primitives, surface recipes, text styles and the ambient clock. */
class ShadingTest {
    /** Records the shading calls by name, with a settable ambient drift. */
    private static final class Shading implements Painter {
        final List<String> calls = new ArrayList<>();
        float drift;

        @Override
        public void fillRect(float x, float y, float w, float h, float radius, int argb) {
            calls.add("fill " + Integer.toHexString(argb));
        }

        @Override
        public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
            calls.add("stroke " + Integer.toHexString(argb));
        }

        @Override
        public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
            calls.add("text " + text + " " + style.weight() + " " + style.size());
        }

        @Override
        public void item(String itemId, float x, float y, float size) {
        }

        @Override
        public void pushClip(float x, float y, float w, float h) {
        }

        @Override
        public void popClip() {
        }

        @Override
        public void pushTransform(float tx, float ty, float scale) {
        }

        @Override
        public void popTransform() {
        }

        @Override
        public void fillGradient(float x, float y, float w, float h, float r, int top, int mid, float stop, int bottom) {
            calls.add("gradient " + Integer.toHexString(top) + " " + Integer.toHexString(mid) + "@" + stop + " "
                    + Integer.toHexString(bottom));
        }

        @Override
        public void fillHorizontalGradient(float x, float y, float w, float h, float r, int left, int mid, float stop,
                int right) {
            calls.add("hgradient @" + stop);
        }

        @Override
        public void strokeGradient(float x, float y, float w, float h, float lw, float r, int top, int bottom,
                float stop) {
            calls.add("edge " + Integer.toHexString(top) + " " + Integer.toHexString(bottom));
        }

        @Override
        public void grain(float x, float y, float w, float h, float r, float peak) {
            calls.add("grain " + peak);
        }

        @Override
        public void shadow(float x, float y, float w, float h, float r, float spread, float dy, int argb) {
            calls.add("shadow " + spread + " " + Integer.toHexString(argb));
        }

        @Override
        public float ambientDrift() {
            return drift;
        }
    }

    @Test
    void drawListRecordsAndReplaysEveryShadingOperation() {
        DrawList list = new DrawList();
        list.fillGradient(0, 0, 10, 10, 2, 0xFF010101, 0xFF020202, 0.45f, 0xFF030303);
        list.fillHorizontalGradient(0, 0, 10, 1, 0, 0x00FFFFFF, 0x80FFFFFF, 0.5f, 0xFFFFFFFF);
        list.strokeGradient(0, 0, 10, 10, 1, 2, 0x1FFFFFFF, 0x0AFFFFFF, 0.35f);
        list.grain(0, 0, 10, 10, 2, 0.03f);
        list.shadow(0, 0, 10, 10, 2, 6, 1, 0x52000000);
        list.text("Hi", 0, 0, TextStyle.TITLE, 0xFFFFFFFF, TextShadow.NONE);
        list.driftGradient(0, 0, 20, 3, 1, 0xFF5B8CFF, 0xFFA66BFF, 0.1f);
        DrawList copy = new DrawList();
        copy.append(list);
        Shading painter = new Shading();
        painter.drift = 1;
        copy.replay(painter);
        assertEquals(List.of("gradient ff010101 ff020202@0.45 ff030303", "hgradient @0.5", "edge 1fffffff affffff",
                "grain 0.03", "shadow 6.0 52000000", "text Hi SEMIBOLD 12.0", "hgradient @0.6"), painter.calls);
    }

    @Test
    void driftMovesTheMidpointOnReplayWithoutRecordingAgain() {
        DrawList list = new DrawList();
        list.driftGradient(0, 0, 20, 3, 1, 0xFF5B8CFF, 0xFFA66BFF, 0.1f);
        Shading painter = new Shading();
        painter.drift = -1;
        list.replay(painter);
        painter.drift = 0;
        list.replay(painter);
        assertEquals(List.of("hgradient @0.4", "hgradient @0.5"), painter.calls);
    }

    @Test
    void modernSurfacesAreLitAndVanillaStaysFlat() {
        Shading modern = new Shading();
        Surfaces.fill(modern, Themes.MODERN, Surfaces.Kind.RAISED, 0, 0, 60, 20, 3, ThemeTokens.SURFACE_RAISED);
        assertEquals("gradient ff232749 ff1a1d3a@0.45 ff151831", modern.calls.get(0));
        assertTrue(modern.calls.contains("grain 0.025"), modern.calls.toString());
        assertTrue(modern.calls.contains("fill 1fffffff"), "the 12 % top highlight: " + modern.calls);

        Shading vanilla = new Shading();
        Surfaces.fill(vanilla, Themes.VANILLA, Surfaces.Kind.RAISED, 0, 0, 60, 20, 3, ThemeTokens.SURFACE_RAISED);
        Surfaces.glassEdge(vanilla, Themes.VANILLA, 0, 0, 60, 20, 0);
        assertEquals(List.of("fill " + Integer.toHexString(Themes.VANILLA.color(ThemeTokens.SURFACE_RAISED)), "grain 0.0",
                "stroke " + Integer.toHexString(Themes.VANILLA.color(ThemeTokens.BORDER))), vanilla.calls);
    }

    @Test
    void translucentSurfacesKeepTheirAlphaAcrossTheGradient() {
        Shading p = new Shading();
        Surfaces.fill(p, Themes.MODERN, Surfaces.Kind.HUD, 0, 0, 100, 30, 4, Themes.MODERN.color(ThemeTokens.HUD_BACKGROUND));
        assertEquals("gradient eb191c38 eb111328@0.45 eb0d0f22", p.calls.get(0));
        // Round 3, more texture: a one-row HUD card gets grain too (grain_hud_min_height 0).
        Shading small = new Shading();
        Surfaces.fill(small, Themes.MODERN, Surfaces.Kind.HUD, 0, 0, 100, 17, 4, 0xEB111328);
        assertTrue(small.calls.stream().anyMatch(c -> c.startsWith("grain")), small.calls.toString());
    }

    @Test
    void sheetsHaveTwoShadowLayersAndADarkOutline() {
        Shading p = new Shading();
        Surfaces.sheet(p, Themes.MODERN, 0, 0, 200, 120, 5, Themes.MODERN.color(ThemeTokens.SURFACE), true);
        assertEquals("shadow 14.0 80030410", p.calls.get(0));
        assertEquals("shadow 2.0 4d000000", p.calls.get(1));
        assertEquals("stroke e6060714", p.calls.getLast(), "the blocky outline (round 8)");
    }

    @Test
    void textStylesMapTheOlderForm() {
        assertEquals(TextStyle.BODY, TextStyle.of(1, false));
        assertEquals(TextStyle.MEDIUM, TextStyle.of(1, true));
        assertEquals(18, TextStyle.of(2, false).size());
        assertEquals(2, TextStyle.of(2, false).scale());
        FixedWidthMeasurer m = new FixedWidthMeasurer();
        assertEquals(12, m.width("ab", TextStyle.BODY));
        assertEquals(24, m.width("ab", TextStyle.of(2, false)));
        assertEquals(m.width("ab", true), m.width("ab", TextStyle.MEDIUM));
    }

    @Test
    void ambientClockSharesOnePhaseAndStopsWithReduceMotion() {
        AnimationClock clock = new AnimationClock();
        AmbientClock ambient = new AmbientClock(clock);
        ambient.update();
        for (int i = 0; i < 25; i++) {
            clock.advanceMillis(100);
            ambient.update();
        }
        // 2.5 s of a 10 s sine: the peak.
        assertEquals(1, ambient.drift(), 1e-4);
        ambient.setPaused(true);
        clock.advanceMillis(100);
        ambient.update();
        assertEquals(2500, ambient.time());
        ambient.setPaused(false);
        clock.setReducedMotion(true);
        assertEquals(0, ambient.drift());
        clock.setReducedMotion(false);
        ambient.setEnabled(false);
        assertEquals(0, ambient.drift());
        ambient.setEnabled(true);
        // 20 Hz steps: 30 ms more does not move it.
        clock.advanceMillis(30);
        ambient.update();
        assertEquals(2500, ambient.time());
    }
}
