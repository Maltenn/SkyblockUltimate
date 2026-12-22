package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
