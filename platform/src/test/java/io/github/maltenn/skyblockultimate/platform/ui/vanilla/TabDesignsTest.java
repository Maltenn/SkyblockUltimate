package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.tab.TabFigures.Figure;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Group;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The second and third design of the tab list; without the game every letter is 6 px wide. */
class TabDesignsTest {
    private static TabHalves.Block block(String title, int rows) {
        List<TabListStyle.Row> lines = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            lines.add(new TabListStyle.Row(TabListStyle.Kind.LABELLED, "Label", "12", null, null, 60));
        }
        return new TabHalves.Block(title, "", 0xFFFFFFFF, lines);
    }

    private static List<TabHalves.Block> blocks(int count, int rows) {
        return IntStream.range(0, count).mapToObj(i -> block("Group " + i, rows)).toList();
    }

    @Test
    void theStripIsOneColumnWhileItFitsAndTightensBeforeItWidens() {
        List<TabHalves.Block> players = List.of(block("Players", 2));
        var roomy = TabStrip.fit(players, blocks(4, 4), List.of("mini12AB"), "Garden", 960, 540, false);
        assertEquals(1, roomy.columns().size());
        assertEquals(TabListStyle.LINE, roomy.line());
        assertTrue(roomy.width() >= 132, "a strip has a width of its own: " + roomy.width());
        var tight = TabStrip.fit(players, blocks(8, 4), List.of("mini12AB"), "Garden", 960, 500, false);
        assertEquals(1, tight.columns().size());
        assertEquals(TabListStyle.LINE_COMPACT, tight.line());
        var two = TabStrip.fit(players, blocks(8, 4), List.of("mini12AB"), "Garden", 960, 360, false);
        assertEquals(2, two.columns().size());
        assertNull(TabStrip.fit(players, blocks(20, 4), List.of("mini12AB"), "Garden", 427, 240, false),
                "the two halves take a list the strip has no room for");
    }

    @Test
    void theStripSaysWhoYouAreInOneLineEach() {
        assertEquals(List.of("mini12AB", "Kiwi, level 246, bank 24.6M", "Bee"), TabStrip.about(List.of(
                new TabSheet.Block("Garden", "mini12AB"), new TabSheet.Block("Kiwi", "Level 246, bank 24.6M"),
                new TabSheet.Block("Bee", ""))));
    }

    @Test
    void aLargeNumberIsNotSaidTwice() {
        var plan = new TabSheet.Plan(List.of(), List.of(new TabSheet.Block("Garden", "")), List.of(
                new Group(Part.HERE, "Visitors", "5", List.of()), new Group(Part.HERE, "Pests", "", List.of(7, 8)),
                new Group(Part.YOU, "Skills", "", List.of(9))));
        var visitors = new TabHalves.Block("Visitors", "5", 0, List.of());
        var rest = TabNumbers.rest(List.of(visitors, block("Pests", 2), block("Skills", 1)), plan,
                List.of(new Figure("5", "Visitors", 0, -1), new Figure("8", "Pests alive", 1, 7), new Figure("54", "Farming", 2, -1)));
        assertEquals(List.of("Pests", "Skills"), rest.stream().map(TabHalves.Block::title).toList());
        assertEquals(1, rest.getFirst().rows().size());
        assertEquals(1, rest.getLast().rows().size(), "the skill's line still says how far it is");
    }

    @Test
    void theNumbersKeepTheirWidthAndGrowColumnsOnALowScreen() {
        var few = TabNumbers.fit(blocks(2, 2), 3, true, 900, 500, false);
        assertEquals(262, few.width());
        var low = TabNumbers.fit(blocks(7, 4), 3, true, 411, 228, false);
        assertNotNull(low);
        assertTrue(low.columns().size() > 2);
        assertNull(TabNumbers.fit(blocks(30, 4), 3, true, 411, 228, false));
    }

    @Test
    void theFootCountsEveryKindOfPlayer() {
        assertEquals("3 coop, 1 guests", TabNumbers.count(List.of(new Group(Part.PLAYERS, "Coop", "3", List.of(1, 2)),
                new Group(Part.PLAYERS, "Guests", "", List.of(4)))));
    }

    @Test
    void barsWithTheirWordsOnThemStandCloser() {
        assertEquals(List.of(5, 21, 37), List.of(BossBarStyle.topInside(12), BossBarStyle.topInside(31), BossBarStyle.topInside(50)));
        assertEquals(33, BossBarStyle.topInside(40), "a bar somewhere else covers its own place and its name's");
        assertEquals("Wither", BossBarStyle.shorten("Wither", 36));
        assertEquals("With…", BossBarStyle.shorten("Withers", 30));
    }
}
