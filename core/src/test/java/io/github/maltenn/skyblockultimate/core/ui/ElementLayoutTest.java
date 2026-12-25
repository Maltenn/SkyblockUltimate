package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.List;
import org.junit.jupiter.api.Test;

class ElementLayoutTest {
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());

    private String draw(Element e, int cols, int rows) {
        LayoutNode node = layout.layout(e, Constraints.UNBOUNDED);
        DrawList list = new DrawList();
        layout.paint(node, 0, 0, Themes.VANILLA, list);
        TextCanvas canvas = new TextCanvas(cols, rows);
        list.replay(canvas);
        return canvas.toString();
    }

    @Test
    void textSizeFollowsTheFontAndBoldSpans() {
        LayoutNode node = layout.layout(Element.text(Span.of("ab"), new Span("cd", null, true)), Constraints.UNBOUNDED);
        assertEquals(12 + 14, node.width());
        assertEquals(9, node.height());
    }

    @Test
    void panelWrapsAColumnOfLines() {
        Element hud = new Element.Box(Element.column(0, Element.text("Purse: 1,234"), Element.text("Bits: 50")),
                BoxStyle.NONE.withBackground(ColorRef.rgb(0)).withPadding(Insets.symmetric(6, 9)));
        LayoutNode node = layout.layout(hud, Constraints.UNBOUNDED);
        assertEquals(12 * 6 + 12, node.width());
        assertEquals(2 * 9 + 18, node.height());
        assertEquals("""
                ..............
                .Purse: 1,234.
                .Bits: 50.....
                ..............
                """, draw(hud, 20, 6));
    }

    @Test
    void rowCentresChildrenAndSharesSpaceWithFlex() {
        Element row = new Element.Flow(true, List.of(Element.text("A"), Element.flex(new Element.Spacer(0, 0)),
                Element.text("B")), 0, Align.CENTER);
        LayoutNode node = layout.layout(row, Constraints.loose(60, 100));
        assertEquals(60, node.width());
        assertEquals(54, node.childX()[2]);
        assertEquals("A        B\n", paintRow(row));
    }

    private String paintRow(Element row) {
        LayoutNode node = layout.layout(row, Constraints.loose(60, 100));
        DrawList list = new DrawList();
        layout.paint(node, 0, 0, Themes.VANILLA, list);
        TextCanvas canvas = new TextCanvas(12, 2);
        list.replay(canvas);
        return canvas.toString();
    }

    @Test
    void stretchGivesEveryChildTheFullCrossSize() {
        Element col = new Element.Flow(false, List.of(Element.text("long text"), Element.bar(0.5f, 0, 2)), 1, Align.STRETCH);
        LayoutNode node = layout.layout(col, Constraints.UNBOUNDED);
        assertEquals(54, node.children().get(1).width());
        assertEquals(9 + 1 + 2, node.height());
    }

    @Test
    void stackAlignsChildren() {
        Element stack = new Element.Stack(List.of(new Element.Spacer(30, 18), Element.text("x")), Anchor.BOTTOM_RIGHT);
        LayoutNode node = layout.layout(stack, Constraints.UNBOUNDED);
        assertEquals(24, node.childX()[1]);
        assertEquals(9, node.childY()[1]);
    }

    @Test
    void constraintsLimitSizes() {
        LayoutNode node = layout.layout(Element.text("much too long"), Constraints.loose(30, 100));
        assertEquals(30, node.width());
    }

    @Test
    void textUsesThemeTokensAndSpanColours() {
        Element t = new Element.Text(List.of(Span.of("a"), Span.of("b", ColorRef.rgb(0x123456))),
                ColorRef.token("accent"), TextShadow.NONE, 1);
        DrawList list = new DrawList();
        layout.paint(layout.layout(t, Constraints.UNBOUNDED), 0, 0, Themes.MODERN, list);
        RecordingPainter rec = new RecordingPainter();
        list.replay(rec);
        assertEquals(List.of("text a 0,0 #FF7C74FF", "text b 6,0 #FF123456"), rec.calls);
    }

    @Test
    void aBadgeOnItsOwnLineIsAsWideAsItsWords() {
        Element column = new Element.Flow(false, List.of(Element.text("A much wider line"),
                Ui.chip("plan", Tone.ACCENT)), 0, Align.STRETCH);
        LayoutNode node = layout.layout(column, Constraints.UNBOUNDED);
        assertEquals(17 * 6, node.children().get(0).width());
        assertEquals(4 * 6 + 6, node.children().get(1).width());
    }

    @Test
    void legacyFormattingBecomesSpans() {
        List<Span> spans = LegacyText.parse("§6Purse: §e§l1,234§r!");
        assertEquals(3, spans.size());
        assertEquals(new Span("Purse: ", ColorRef.rgb(0xFFAA00), false), spans.get(0));
        assertEquals(new Span("1,234", ColorRef.rgb(0xFFFF55), true), spans.get(1));
        assertEquals(new Span("!", null, false), spans.get(2));
        assertEquals("Purse: 1,234!", LegacyText.strip("§6Purse: §e§l1,234§r!"));
    }

    @Test
    void flexibleChildrenShareAColumnByWeightAndEndAlignsRight() {
        Element column = new Element.Flow(false, List.of(new Element.Spacer(20, 10), new Element.Flex(new Element.Spacer(10, 0), 1),
                new Element.Flex(new Element.Spacer(10, 0), 3)), 0, Align.END);
        LayoutNode node = layout.layout(column, Constraints.loose(100, 50));
        assertEquals(10, node.children().get(1).height());
        assertEquals(30, node.children().get(2).height());
        assertEquals(List.of(0f, 10f, 20f), List.of(node.childY()[0], node.childY()[1], node.childY()[2]));
        assertEquals(10, node.childX()[1], "at the right edge");
    }

    @Test
    void aValueWithoutANameLeavesNoEmptyLine() {
        ElementLayout panel = layout.forNarrowPanels();
        float line = panel.layout(Element.text(Span.of("Strength")), Constraints.UNBOUNDED).height();
        float wide = panel.layout(Element.text(Span.of("Strength")), Constraints.UNBOUNDED).width();
        for (float room = wide; room < wide + 12; room++) {
            assertEquals(line, panel.layout(io.github.maltenn.skyblockultimate.api.ui.Ui.row("", "Strength"),
                    Constraints.loose(room, 100)).height(), "with " + room);
        }
    }

    @Test
    void aTooNarrowLineIsCutAtTheLastWordThatHasRoom() {
        // One word in two colours has no place to break.
        Element word = Element.text(Span.of("Purse:"), Span.of("1,234,567"));
        java.util.function.BiFunction<Element, Float, String> shown = (text, width) -> {
            DrawList list = new DrawList();
            ElementLayout beside = layout.forNarrowPanels();
            beside.paint(beside.layout(text, Constraints.loose(width, 100)), 0, 0, Themes.MODERN, list);
            var painter = new RecordingPainter();
            list.replay(painter);
            return String.join("", painter.calls.stream().map(c -> c.replaceAll("^text (.*) \\S+ #\\w+$", "$1")).toList());
        };
        assertEquals("Purse:1,234,567", shown.apply(word, 90f));
        assertEquals("Purse:1,…", shown.apply(word, 54f));
        assertEquals("Purs…", shown.apply(word, 30f));
        // Two words take two lines, and nothing is cut.
        Element words = Element.text(Span.of("Purse "), Span.of("1,234,567"));
        assertEquals("Purse 1,234,567", shown.apply(words, 90f));
        assertEquals("Purse1,234,567", shown.apply(words, 54f));
        assertEquals("Purs…", shown.apply(words, 30f));
    }

    @Test
    void aFullPictureSquareIsOneFillAndAMeterShowsItsShare() {
        java.util.function.Function<Element, List<String>> calls = e -> {
            DrawList list = new DrawList();
            layout.paint(layout.layout(e, Constraints.UNBOUNDED), 0, 0, Themes.VANILLA, list);
            var painter = new RecordingPainter();
            list.replay(painter);
            return painter.calls;
        };
        ColorRef red = ColorRef.argb(0xFFCC2222), dark = ColorRef.argb(0xFF222222);
        assertEquals(List.of("fill 0,0 4x4 #FFCC2222"), calls.apply(new Element.Bar(1, 4, 4, red, red)));
        List<String> half = calls.apply(new Element.Bar(0.5f, 40, 4, red, dark));
        assertTrue(half.contains("fill 0,0 40x4 #FF222222") && half.contains("fill 0,0 20x4 #FFCC2222"), half.toString());
        List<String> none = calls.apply(new Element.Bar(0, 40, 4, red, dark));
        assertTrue(none.stream().noneMatch(c -> c.endsWith("#FFCC2222")), none.toString());
    }

    @Test
    void aWarningIsFoundWhereverItStands() {
        Element warning = Element.text(new Span("Full", io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.WARNING, false));
        assertTrue(ElementLayout.warns(new Element.Stack(List.of(new Element.Spacer(1, 1), Element.flex(warning)), Anchor.CENTER)));
        assertFalse(ElementLayout.warns(new Element.Stack(List.of(new Element.Spacer(1, 1), Element.text("Full")), Anchor.CENTER)));
    }

    @Test
    void aFoldedCardKeepsDangerThenWarningThenTheRest() {
        java.util.function.BiFunction<String, ColorRef, Element> row = (text, color) ->
                Element.text(new Span(text, color, false));
        var plain = io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.TEXT;
        Element.Box card = new Element.Box(new Element.Flow(false, List.of(row.apply("A", plain),
                row.apply("Soon", io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.WARNING), row.apply("B", plain),
                row.apply("Dead", io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.DANGER)), 2, Align.START),
                io.github.maltenn.skyblockultimate.api.ui.BoxStyle.HUD_PANEL);
        java.util.function.IntFunction<List<String>> kept = max -> ((Element.Flow) ElementLayout.fold(card, max, false).child())
                .children().stream().map(e -> ((Element.Text) e).spans().getFirst().text()).toList();
        assertEquals(List.of("Dead"), kept.apply(1));
        assertEquals(List.of("Soon", "Dead"), kept.apply(2), "in the card's own order");
        assertEquals(List.of("A", "Soon", "Dead"), kept.apply(3));
        assertFalse(ElementLayout.warns(row.apply("−2M", io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.DANGER)),
                "a loss does not hold a card on the HUD");
    }

    @Test
    void aMeterWithoutAMeaningIsTheNormalGradient() {
        var ui = io.github.maltenn.skyblockultimate.api.ui.Ui.meter(0.5f);
        assertEquals(ui, io.github.maltenn.skyblockultimate.api.ui.Ui.meter(0.5f,
                io.github.maltenn.skyblockultimate.api.ui.Tone.NEUTRAL), "never a white bar");
    }

    /** The Spirit Leap panel showed no player at all in a small window: the badge found no room and took its row along. */
    @Test
    void aBadgeBesideARowKeepsTheRowInANarrowCard() {
        Element line = Element.row(Ui.ROW_GAP, Ui.chip("M", Tone.ACCENT),
                Ui.row("Moss_Lantern", Span.of("Lv 42"), Span.of(" \u00b7 Wither key")));
        for (float room : new float[] {60, 90, 120, 160, 400}) {
            LayoutNode node = layout.forNarrowPanels().layout(Ui.card(Ui.header("Spirit Leap"), line), Constraints.loose(room, 1000));
            DrawList list = new DrawList();
            layout.paint(node, 0, 0, Themes.VANILLA, list);
            TextCanvas canvas = new TextCanvas(80, 16);
            list.replay(canvas);
            String drawn = canvas.toString();
            assertTrue(drawn.contains("Moss") && drawn.contains("42"), room + ":\n" + drawn);
            assertTrue(room < 90 || drawn.contains("M ") || drawn.contains("M."), room + ":\n" + drawn);
        }
    }

    @Test
    void buttonsWithoutRoomGoOnBelowTheFirst() {
        var cells = new java.util.ArrayList<Element>();
        cells.add(new Element.ItemIcon("minecraft:chest", 12));
        for (int i = 1; i <= 9; i++) {
            cells.add(new Element.Box(new Element.Stack(List.of(new Element.Spacer(12, 12),
                    Element.text(Integer.toString(i))), Anchor.CENTER), BoxStyle.NONE));
        }
        Element row = new Element.Flow(true, cells, 1, Align.CENTER);
        ElementLayout narrow = layout.forNarrowPanels();
        LayoutNode node = narrow.layout(row, Constraints.loose(80, 1000));
        assertEquals(2, node.children().size());
        assertTrue(node.width() <= 80);
        assertEquals(13, node.children().get(1).childX()[1], 0.01, "under the first button");
        for (float width : new float[] {40, 80, 100, 130}) {
            DrawList list = new DrawList();
            narrow.paint(narrow.layout(row, Constraints.loose(width, 1000)), 0, 0, Themes.VANILLA, list);
            TextCanvas canvas = new TextCanvas(40, 30);
            list.replay(canvas);
            for (int i = 1; i <= 9; i++) assertTrue(canvas.toString().contains("" + i), i + " at " + width);
        }
        assertEquals(1 + 9, narrow.layout(row, Constraints.loose(200, 1000)).children().size(), "one line with room");
    }

    /** Widths in our font are fractions, whose sums differ in the last digits with their order. */
    @Test
    void buttonsOfFractionalWidthsKeepTheirLinesWhateverTheRoom() {
        TextMeasurer fractions = new TextMeasurer() {
            @Override
            public float width(String text, TextStyle style) {
                float w = 0;
                for (int i = 0; i < text.length(); i++) w += 7.13f + (text.charAt(i) - '0') * 0.37f;
                return w;
            }

            @Override
            public float lineHeight() {
                return 9;
            }
        };
        ElementLayout narrow = new ElementLayout(fractions).forNarrowPanels();
        for (int first = 10; first <= 60; first++) {
            var cells = new java.util.ArrayList<Element>();
            cells.add(new Element.Spacer(12, 12));
            for (int i = 0; i < 9; i++) {
                cells.add(new Element.Box(new Element.Stack(List.of(new Element.Spacer(12, 12),
                        Element.text(Integer.toString(first + i))), Anchor.CENTER), BoxStyle.NONE));
            }
            Element card = Ui.card(Element.EMPTY, List.of(new Element.Flow(false,
                    List.of(new Element.Flow(true, cells, 1, Align.CENTER)), 1, Align.START)));
            for (int count = 3; count <= 10; count++) {
                // The room is just what the first buttons take, or a last digit more or less.
                float exact = narrow.layout(Ui.card(Element.EMPTY, List.of(new Element.Flow(true, cells.subList(0, count), 1,
                        Align.CENTER))), Constraints.UNBOUNDED).width();
                for (float room : new float[] {Math.nextDown(exact), exact, Math.nextUp(exact)}) {
                    LayoutNode node = narrow.layout(card, Constraints.loose(room, Float.POSITIVE_INFINITY));
                    var ends = new java.util.ArrayList<Float>();
                    buttons(node, 0, 0, ends, node);
                    String where = "from " + first + ", room for " + (count - 1) + " at " + room;
                    assertEquals(9, ends.size(), where);
                    assertEquals(count - 1, ends.stream().filter(y -> y.equals(ends.getFirst())).count(), where);
                }
            }
        }
    }

    private static void buttons(LayoutNode node, float x, float y, List<Float> ends, LayoutNode card) {
        if (node.element() instanceof Element.Box && node != card) {
            assertTrue(x + node.width() <= card.width() + 0.02f && y + node.height() <= card.height() + 0.02f, "inside the card");
            ends.add(y + node.height());
        }
        for (int i = 0; i < node.children().size(); i++) {
            buttons(node.children().get(i), x + node.childX()[i], y + node.childY()[i], ends, card);
        }
    }

    @Test
    void aBadgeWithoutRoomLeavesTheWordsBesideIt() {
        Element line = Element.row(Ui.ROW_GAP, Ui.chip("Shared", Tone.SUCCESS), Element.text("Enchanted Diamond"));
        LayoutNode node = layout.forNarrowPanels().layout(line, Constraints.loose(60, 1000));
        DrawList list = new DrawList();
        layout.paint(node, 0, 0, Themes.VANILLA, list);
        TextCanvas canvas = new TextCanvas(40, 6);
        list.replay(canvas);
        assertTrue(canvas.toString().contains("Enchanted"), canvas.toString());
    }
}
