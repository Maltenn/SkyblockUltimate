package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The design system's components, theme radii, shadows and flat text on cards. */
class DesignSystemTest {
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());

    /** Painter that keeps the shadow mode and radius too. */
    private static final class Detail implements Painter {
        final List<String> calls = new ArrayList<>();

        @Override
        public void fillRect(float x, float y, float w, float h, float radius, int argb) {
            calls.add("fill " + x + "," + y + " " + w + "x" + h + " r" + radius + " " + Integer.toHexString(argb));
        }

        @Override
        public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
            calls.add("stroke r" + radius);
        }

        @Override
        public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
            calls.add("text " + text + " " + x + "," + y + " " + shadow);
        }

        @Override
        public void item(String itemId, float x, float y, float size) {
            calls.add("item " + itemId);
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
    }

    private List<String> paint(Element e, Theme theme) {
        DrawList list = new DrawList();
        layout.paint(layout.layout(e, Constraints.UNBOUNDED), 0, 0, theme, list);
        Detail d = new Detail();
        list.replay(d);
        return d.calls;
    }

    @Test
    void rowsPutTheValueAgainstTheRightEdgeOfTheCard() {
        // Fixed-width measurer: 6 px per character. Widest row decides the card width.
        Element card = Ui.card("Garden", Ui.row("Copper", "12,480"), Ui.row("Pests", "4", Tone.WARNING));
        LayoutNode node = layout.layout(card, Constraints.UNBOUNDED);
        // "Copper" 36 + gap 10 + "12,480" 36 = 82, plus padding 5 + 5 + border 1 + 1.
        assertEquals(94, node.width());
        List<String> calls = paint(card, Themes.MODERN);
        float copperValue = xOf(calls, "12,480");
        float pestsValue = xOf(calls, "4");
        assertEquals(copperValue + 6 * 6, pestsValue + 6, "values share one right edge");
    }

    @Test
    void textOnACardIsFlatInModernAndShadowedInVanilla() {
        Element card = Element.panel(Element.text("Hi"));
        assertTrue(paint(card, Themes.MODERN).contains("text Hi 6.0,5.0 NONE"));
        // Vanilla: no hairline, so the text sits at the padding; and the game shadow stays.
        assertTrue(paint(card, Themes.VANILLA).stream().anyMatch(c -> c.startsWith("text Hi") && c.endsWith("SHADOW")));
        // Off a surface the shadow is kept, so text over the world stays readable.
        assertEquals(List.of("text Hi 0.0,0.0 SHADOW"), paint(Element.text("Hi"), Themes.MODERN));
    }

    @Test
    void panelsTakeTheirRadiusAndShadowFromTheTheme() {
        List<String> modern = paint(Element.panel(Element.text("Hi")), Themes.MODERN);
        float r = Themes.MODERN.number(ThemeTokens.RADIUS, 0);
        // The lit fill first (no shadow on the HUD, design-language.md 4.5.5), its top highlight in
        // three pieces (fading ends), then the edge: hud_border and the glass tint over it.
        assertTrue(modern.get(0).startsWith("fill 0.0,0.0 ") && modern.get(0).contains(" r" + r + " "), modern.get(0));
        assertEquals(4, modern.stream().filter(c -> c.startsWith("fill")).count(), modern.toString());
        assertEquals(2, modern.stream().filter(c -> c.equals("stroke r" + r)).count(), modern.toString());
        // Vanilla: square, no shadow (transparent), no hairline (transparent).
        List<String> vanilla = paint(Element.panel(Element.text("Hi")), Themes.VANILLA);
        assertEquals(1, vanilla.stream().filter(c -> c.startsWith("fill") || c.startsWith("stroke")).count());
        assertTrue(vanilla.get(0).contains(" r0.0 "));
    }

    @Test
    void themeRadiusSentinelsResolve() {
        assertEquals(3, ElementLayout.radius(BoxStyle.HUD_PANEL, Themes.MODERN));
        assertEquals(2, ElementLayout.radius(BoxStyle.NONE.withRadius(BoxStyle.RADIUS_THEME_SMALL), Themes.MODERN));
        assertEquals(5, ElementLayout.radius(BoxStyle.NONE.withRadius(BoxStyle.RADIUS_THEME_LARGE), Themes.MODERN));
        assertEquals(3, ElementLayout.radius(BoxStyle.NONE.withRadius(3), Themes.MODERN));
        assertEquals(0, ElementLayout.radius(BoxStyle.HUD_PANEL, Themes.VANILLA));
    }

    @Test
    void metersSpanTheCardAndRoundTheirEnds() {
        Element card = Ui.card(Ui.row("Progress", "72%"), Ui.meter(0.5f));
        List<String> calls = paint(card, Themes.MODERN);
        // Track then fill, both 3 high; the fill is half the track.
        List<String> bars = calls.stream().filter(c -> c.contains("x3.0 ")).toList();
        assertEquals(2, bars.size(), calls.toString());
        float track = Float.parseFloat(bars.get(0).split(" ")[2].split("x")[0]);
        float fill = Float.parseFloat(bars.get(1).split(" ")[2].split("x")[0]);
        assertEquals(track / 2, fill);
        assertEquals(6 * "Progress".length() + Ui.LABEL_GAP + 6 * 3, track);
        assertTrue(bars.get(0).contains(" r1.5 "), "radius capped at half the height");
    }

    @Test
    void chipsAndEmptyCards() {
        List<String> chip = paint(Ui.chip("Live", Tone.SUCCESS), Themes.MODERN);
        assertEquals("fill 0.0,0.0 30.0x11.0 r2.0 " + Integer.toHexString(Themes.MODERN.color(ThemeTokens.SUCCESS_SOFT)),
                chip.get(0));
        assertEquals("text Live 3.0,1.0 NONE", chip.get(1));
        assertEquals(Element.EMPTY, Ui.card(Element.EMPTY, Element.EMPTY));
        Element header = Ui.header("minecraft:wheat", "Garden", Ui.chip("4", Tone.WARNING));
        assertTrue(paint(Ui.card(header, List.of(Ui.row("a", "b"))), Themes.MODERN).contains("item minecraft:wheat"));
    }

    @Test
    void headerGetsMoreRoomThanRows() {
        Element card = Ui.card("T", Ui.row("a", "1"), Ui.row("b", "2"));
        List<String> calls = paint(card, Themes.MODERN);
        float title = yOf(calls, "T");
        float first = yOf(calls, "a");
        float second = yOf(calls, "b");
        assertEquals(Ui.HEADER_GAP, first - title - 9);
        assertEquals(Ui.ROW_GAP, second - first - 9);
        assertFalse(calls.isEmpty());
    }

    @Test
    void alphaPainterFadesEveryColour() {
        RecordingPainter rec = new RecordingPainter();
        AlphaPainter fader = new AlphaPainter().wrap(rec, 0.5f);
        fader.fillRect(0, 0, 1, 1, 0, 0xFF112233);
        fader.text("x", 0, 0, 1, 0x80FFFFFF, false, TextShadow.NONE);
        fader.item("minecraft:stone", 0, 0, 16);
        fader.text("y", 0, 0, 1, 0x08FFFFFF, false, TextShadow.NONE);
        assertEquals(List.of("fill 0,0 1x1 #80112233", "text x 0,0 #40FFFFFF"), rec.calls);
        assertEquals(0xFF000000, AlphaPainter.fade(0xFF000000, 1));
        assertEquals(Span.of("a").text(), "a");
    }

    private static float xOf(List<String> calls, String text) {
        return Float.parseFloat(find(calls, text).split(" ")[2].split(",")[0]);
    }

    private static float yOf(List<String> calls, String text) {
        return Float.parseFloat(find(calls, text).split(" ")[2].split(",")[1]);
    }

    private static String find(List<String> calls, String text) {
        return calls.stream().filter(c -> c.startsWith("text " + text + " ")).findFirst().orElseThrow();
    }

    @Test
    void swatchesReadHexColours() {
        assertEquals(0xFFFF5555, io.github.maltenn.skyblockultimate.core.ui.widget.Swatch.parse("FFFF5555").getAsInt());
        assertEquals(0xFF123456, io.github.maltenn.skyblockultimate.core.ui.widget.Swatch.parse("#123456").getAsInt());
        assertTrue(io.github.maltenn.skyblockultimate.core.ui.widget.Swatch.parse("red").isEmpty());
        assertTrue(io.github.maltenn.skyblockultimate.core.ui.widget.Swatch.parse("12345").isEmpty());
    }
}
