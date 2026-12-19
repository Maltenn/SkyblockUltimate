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
        return paint(layout, e, theme);
    }

    private static List<String> paint(ElementLayout layout, Element e, Theme theme) {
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
        // "Copper" 36 + gap 8 + "12,480" in Medium 42 (the fixed measurer adds 1 per bold
        // character) = 86, plus padding 6 + 6 with the edge inside it.
        assertEquals(98, node.width());
        // A short card is held at the 96 minimum (design-language.md 9.11), its value still at the edge.
        Element small = Ui.card(Ui.row("a", "1"));
        assertEquals(BoxStyle.HUD_MIN_WIDTH, layout.layout(small, Constraints.UNBOUNDED).width());
        assertEquals(BoxStyle.HUD_MIN_WIDTH - 6 - 7, xOf(paint(small, Themes.MODERN), "1"));
        List<String> calls = paint(card, Themes.MODERN);
        float copperValue = xOf(calls, "12,480");
        float pestsValue = xOf(calls, "4");
        assertEquals(copperValue + 6 * 7, pestsValue + 7, "values share one right edge");
    }

    @Test
    void textOnACardIsFlatInModernAndShadowedInVanilla() {
        Element card = Element.panel(Element.text("Hi"));
        assertTrue(paint(card, Themes.MODERN).contains("text Hi 6.0,4.0 NONE"));
        // Vanilla: no hairline, so the text sits at the padding; and the game shadow stays.
        assertTrue(paint(card, Themes.VANILLA).stream().anyMatch(c -> c.startsWith("text Hi") && c.endsWith("SHADOW")));
        // Off a surface the shadow is kept, so text over the world stays readable.
        assertEquals(List.of("text Hi 0.0,0.0 SHADOW"), paint(Element.text("Hi"), Themes.MODERN));
    }

    @Test
    void panelsTakeTheirRadiusAndShadowFromTheTheme() {
        List<String> modern = paint(Element.panel(Element.text("Hi")), Themes.MODERN);
        // Round 7, blocky HUD cards in Overhaul: square. The lit fill first (no shadow on the HUD,
        // design-language.md 4.5.5), then the 1 px bevel inside (light top and left, dark bottom
        // and right) in place of the fading highlight and bottom shade, then the dark outline.
        assertTrue(modern.get(0).startsWith("fill 0.0,0.0 ") && modern.get(0).contains(" r0.0 "), modern.get(0));
        assertEquals(5, modern.stream().filter(c -> c.startsWith("fill")).count(), modern.toString());
        assertEquals(1, modern.stream().filter(c -> c.equals("stroke r0.0")).count(), modern.toString());
        // Vanilla: square, no shadow (transparent), no hairline (transparent).
        List<String> vanilla = paint(Element.panel(Element.text("Hi")), Themes.VANILLA);
        assertEquals(1, vanilla.stream().filter(c -> c.startsWith("fill") || c.startsWith("stroke")).count());
        assertTrue(vanilla.get(0).contains(" r0.0 "));
    }

    @Test
    void themeRadiusSentinelsResolve() {
        // Round 8: everything in Overhaul is blocky (square), also a box that asks for its own radius.
        assertEquals(0, ElementLayout.radius(BoxStyle.HUD_PANEL, Themes.MODERN));
        assertEquals(0, ElementLayout.radius(BoxStyle.NONE.withRadius(BoxStyle.RADIUS_THEME_SMALL), Themes.MODERN));
        assertEquals(0, ElementLayout.radius(BoxStyle.NONE.withRadius(BoxStyle.RADIUS_THEME_LARGE), Themes.MODERN));
        assertEquals(0, ElementLayout.radius(BoxStyle.NONE.withRadius(3), Themes.MODERN));
        // A theme that rounds still gets what its tokens and boxes say.
        Theme round = Themes.MODERN.derive(io.github.maltenn.skyblockultimate.api.Id.of("round"), java.util.Map.of(),
                java.util.Map.of("blocky", 0f, "hud_blocky", 0f, "radius_small", 2f, "radius_hud", 4f, "radius_large", 5f));
        assertEquals(4, ElementLayout.radius(BoxStyle.HUD_PANEL, round));
        assertEquals(2, ElementLayout.radius(BoxStyle.NONE.withRadius(BoxStyle.RADIUS_THEME_SMALL), round));
        assertEquals(5, ElementLayout.radius(BoxStyle.NONE.withRadius(BoxStyle.RADIUS_THEME_LARGE), round));
        assertEquals(3, ElementLayout.radius(BoxStyle.NONE.withRadius(3), round));
        assertEquals(0, ElementLayout.radius(BoxStyle.HUD_PANEL, Themes.VANILLA));
    }

    @Test
    void metersSpanTheCardWithSquareEnds() {
        Element card = Ui.card(Ui.row("Progress", "72%"), Ui.meter(0.5f));
        List<String> calls = paint(card, Themes.MODERN);
        // Track then fill, both 3 high; the fill is half the track.
        List<String> bars = calls.stream().filter(c -> c.contains("x3.0 ")).toList();
        assertEquals(2, bars.size(), calls.toString());
        float track = Float.parseFloat(bars.get(0).split(" ")[2].split("x")[0]);
        float fill = Float.parseFloat(bars.get(1).split(" ")[2].split("x")[0]);
        assertEquals(track / 2, fill);
        // The card is as wide as its row (round 11), and the meter spans it less the padding.
        float cardWidth = Float.parseFloat(calls.getFirst().split(" ")[2].split("x")[0]);
        assertEquals(cardWidth - 12, track, calls.toString());
        // 4 between the last row and the meter.
        float meterY = Float.parseFloat(bars.get(0).split(" ")[1].split(",")[1]);
        assertEquals(yOf(calls, "Progress") + 9 + Ui.METER_GAP, meterY);
        assertTrue(bars.get(0).contains(" r0.0 "), "blocky: square ends (round 8)");
    }

    @Test
    void chipsAndEmptyCards() {
        List<String> chip = paint(Ui.chip("Live", Tone.SUCCESS), Themes.MODERN);
        assertEquals("fill 0.0,0.0 30.0x11.0 r0.0 " + Integer.toHexString(Themes.MODERN.color(ThemeTokens.SUCCESS_SOFT)),
                chip.get(0));
        assertEquals("text Live 3.0,1.0 NONE", chip.get(1));
        assertEquals(Element.EMPTY, Ui.card(Element.EMPTY, Element.EMPTY));
        Element header = Ui.header("minecraft:wheat", "Garden", Ui.chip("4", Tone.WARNING));
        assertTrue(paint(Ui.card(header, List.of(Ui.row("a", "b"))), Themes.MODERN).contains("item minecraft:wheat"));
    }

    @Test
    void cardsFoldRowsPastFourIntoOneMoreLine() {
        Element card = Ui.card("T", Ui.row("a", "1"), Ui.row("b", "2"), Ui.row("c", "3"), Ui.row("d", "4"),
                Ui.meter(0.5f));
        ElementLayout hud = new ElementLayout(new FixedWidthMeasurer(), Ui.MAX_ROWS);
        List<String> calls = paint(hud, card, Themes.MODERN);
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text b ")), calls.toString());
        assertFalse(calls.stream().anyMatch(c -> c.startsWith("text c ")), calls.toString());
        // Title, a, b and "+2 more" for c and d: four lines; the meter stays.
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text +2 more ")), calls.toString());
        assertEquals(2, calls.stream().filter(c -> c.contains("x3.0 ")).count(), calls.toString());
        // Four lines are shown as they are, and the editor's layout (no limit) shows every line.
        List<String> four = paint(hud, Ui.card(Ui.row("a", "1"), Ui.row("b", "2"), Ui.row("c", "3"),
                Ui.row("d", "4")), Themes.MODERN);
        assertTrue(four.stream().anyMatch(c -> c.startsWith("text d ")), four.toString());
        assertTrue(paint(card, Themes.MODERN).stream().anyMatch(c -> c.startsWith("text d ")));
    }

    @Test
    void oneLineCardIsSeventeenHigh() {
        // 4 + 9 + 4 (section 9.11); three rows 41.
        assertEquals(17, layout.layout(Ui.card(Ui.row("a", "1")), Constraints.UNBOUNDED).height());
        assertEquals(41, layout.layout(Ui.card(Ui.row("a", "1"), Ui.row("b", "2"), Ui.row("c", "3")),
                Constraints.UNBOUNDED).height());
    }

    @Test
    void headerSitsOneRowGapAboveTheRows() {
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
