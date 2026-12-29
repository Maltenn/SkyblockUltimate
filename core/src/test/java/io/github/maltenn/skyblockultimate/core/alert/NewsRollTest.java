package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class NewsRollTest {
    private static final ToastStack.Card CARD = new ToastStack.Card("minecraft:clock", "Dark Auction", "in 2 minutes", 1, 20);
    private final TextMeasurer measurer = new FixedWidthMeasurer();
    private final ClientThread thread = new ClientThread();
    private final ValueRegistry values = new ValueRegistry(thread);
    private final AnimationClock clock = new AnimationClock();
    private final NewsRoll roll = new NewsRoll();

    NewsRollTest() {
        thread.bindToCurrentThread();
    }

    private List<String> frame() {
        LayoutNode node = new ElementLayout(measurer).layout(NewsRoll.blocks(List.of(CARD)), Constraints.UNBOUNDED);
        DrawList list = new DrawList();
        new ElementLayout(measurer).paint(node, 0, 0, Themes.MODERN, list);
        RecordingPainter painter = new RecordingPainter();
        assertTrue(roll.paint(painter, list, values, measurer, Themes.MODERN, clock, 300, 8, 1, node.width(), 480));
        return painter.calls;
    }

    @Test
    void aBlockIsAsWideAsItsWordsAndItsPicture() {
        Element blocks = NewsRoll.blocks(List.of(CARD, CARD));
        LayoutNode node = new ElementLayout(measurer).layout(blocks, Constraints.UNBOUNDED);
        assertEquals(NewsRoll.width(CARD, measurer), node.width(), 1);
        assertTrue(node.height() >= 2 * NewsRoll.HEIGHT + NewsRoll.GAP, "height " + node.height());
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void itComesInOpensAndIsStillWithReducedMotion(MotionStyle style) {
        clock.setStyle(style);
        values.publish(AlertCenter.SLOTS.getFirst()).set(CARD);
        List<String> first = frame();
        clock.advanceMillis(90);
        clock.advanceMillis(90);
        List<String> later = frame();
        assertFalse(first.equals(later), "it moves");
        for (int i = 0; i < 8; i++) {
            clock.advanceMillis(90);
        }
        List<String> open = frame();
        clock.setReducedMotion(true);
        assertEquals(open, frame(), "fully open is what a player without motion sees at once");
    }

    @Test
    void theSampleInTheEditorIsDrawnAsUsual() {
        assertFalse(roll.paint(new RecordingPainter(), new DrawList(), values, measurer, Themes.MODERN, clock, 0, 0, 1, 100, 480));
    }

    @Test
    void aVeryLongLineIsCut() {
        assertEquals(46, NewsRoll.cut("x".repeat(90), 46).length());
        assertEquals("short", NewsRoll.cut("short", 46));
    }
}
