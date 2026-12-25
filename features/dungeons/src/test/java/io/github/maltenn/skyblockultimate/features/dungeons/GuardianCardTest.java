package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class GuardianCardTest {
    @Test
    void shortUnits() {
        assertEquals("950", GuardianCard.shortHealth(950));
        assertEquals("820k", GuardianCard.shortHealth(820000));
        assertEquals("1.2M", GuardianCard.shortHealth(1200000));
        assertEquals("120M", GuardianCard.shortHealth(120000000));
        assertEquals("1B", GuardianCard.shortHealth(1000000000));
    }

    @Test
    void longestCallsAndAllFourPercentagesSurviveRuntimeLayout() {
        var board = new GuardianBoard(0);
        board.sidebar(GuardianBoard.lines(List.of("- Healthy 1M", "- Reinforced 1M", "- Laser 1M", "- Chaos 1M"), 0), 0);
        board.update(0, 10, 15, 30);
        for (String call : List.of("Reinforced revived", "Revive in 10.0s")) {
            // Stress both calls with four three-digit values even though a real window has a zero.
            board.revived = call.startsWith("Reinforced") ? GuardianKind.REINFORCED : null;
            board.tenths = 100L;
            var card = GuardianCard.fight(board, "both");
            for (boolean expanded : List.of(false, true)) {
                int limit = expanded ? Ui.MAX_ROWS : Ui.DEFAULT_ROWS;
                var layout = new ElementLayout(new FixedWidthMeasurer(), limit, expanded);
                var box = layout.folded((Element.Box) card.render(expanded));
                var panel = layout.layout(box, Constraints.UNBOUNDED);
                var lines = panel.children().getFirst().children();
                assertEquals(limit, lines.size());
                assertEquals("Guardians 4M · 100% " + call, text(lines.getFirst()));
                assertEquals("Healthy  100%  · Reinforced  100% Laser  100%  · Chaos  100%", text(lines.get(1)));
                if (expanded) {
                    assertEquals("0% apart · 0 revived", text(lines.get(2)));
                    assertEquals("4 read from the sidebar", text(lines.get(3)));
                }
                assertFalse(text(panel).contains("more"));
                assertTrue(Float.isFinite(panel.width()) && panel.width() <= 320, "width " + panel.width());
            }
        }
    }

    private static String text(LayoutNode node) {
        var result = new StringJoiner(" ");
        if (node.element() instanceof Element.Text line)
            for (var span : line.spans()) result.add(span.text());
        for (int i = 0; i < node.children().size(); i++) {
            var child = node.children().get(i);
            assertTrue(node.childX()[i] + child.width() <= node.width() + .01f);
            String part = text(child);
            if (!part.isEmpty()) result.add(part);
        }
        return result.toString();
    }
}
