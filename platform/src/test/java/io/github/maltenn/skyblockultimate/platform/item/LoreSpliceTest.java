package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class LoreSpliceTest {
    @Test
    void vanillaPrefixRemovalKeepsTitleLoreAndMenuAnchors() {
        String server = new String("Silk Touch");
        var lore = List.of(server, "Efficiency 5", "RARE");
        var lines = new ArrayList<>(List.of("Silk Touch", "Efficiency V", "Silk Touch", "Fortune III",
                server, "Efficiency 5", "RARE", "Efficiency V"));
        LoreSplice.removeVanilla(lines, lore, List.of("Efficiency V", "Silk Touch"));
        assertEquals(2, LoreSplice.locate(lines, lore));
        assertSame(server, lines.get(2));
        var extra = new Tooltips.MenuLine(1, new TooltipLine("Cost", TooltipLine.GRAY));
        LoreSplice.insertMenuLines(lines, lore, List.of(extra), s -> s, TooltipLine::text);
        assertEquals(List.of("Silk Touch", "Fortune III", "Silk Touch", "Efficiency 5", "Cost",
                "RARE", "Efficiency V"), lines);
    }

    /** The game's styled lore is Lists.transform: each read builds new, equal lines (the first version compared identity). */
    @Test
    void loreThatIsRebuiltOnEveryReadIsStillFound() {
        var lore = com.google.common.collect.Lists.transform(List.of("Efficiency 5", "RARE"), line -> new String(line));
        var lines = new ArrayList<>(List.of("Book", "Efficiency V"));
        lines.addAll(lore);
        LoreSplice.removeVanilla(lines, lore, List.of("Efficiency V"));
        assertEquals(List.of("Book", "Efficiency 5", "RARE"), lines);
    }

    @Test
    void missingOrInterruptedServerLoreKeepsVanilla() {
        var lore = List.of(new String("Efficiency V"), "RARE");
        var lines = new ArrayList<>(List.of("Title", "Efficiency V", "RARE"));
        LoreSplice.removeVanilla(lines, lore, List.of("Efficiency V"));
        assertEquals(3, lines.size());
        lines.add(2, lore.getFirst());
        lines.add(3, "Changed");
        LoreSplice.removeVanilla(lines, lore, List.of("Efficiency V"));
        assertEquals(5, lines.size());
    }

    @Test
    void insertUnderTitleOrTimersAndLeaveChangedLoreAlone() {
        var lines = new ArrayList<>(List.of("Event", "Extra", "Starts in: 44h", "Ends in: 23h", "Tail"));
        var lore = List.of("Starts in: 44h", "Ends in: 23h");
        var start = new Tooltips.MenuLine(0, new TooltipLine("Start", TooltipLine.GRAY));
        var end = new Tooltips.MenuLine(1, new TooltipLine("End", TooltipLine.GRAY));
        LoreSplice.insertMenuLines(lines, lore, List.of(start, end), s -> s, TooltipLine::text);
        assertEquals(List.of("Event", "Extra", "Starts in: 44h", "Start", "Ends in: 23h", "End", "Tail"), lines);
        LoreSplice.insertMenuLines(lines, lore, List.of(start), s -> s, TooltipLine::text);
        assertEquals(7, lines.size());
        var day = new ArrayList<>(List.of("Day 31"));
        LoreSplice.insertMenuLines(day, List.of(), List.of(new Tooltips.MenuLine(-1, start.line())),
                s -> s, TooltipLine::text);
        assertEquals(List.of("Day 31", "Start"), day);
    }

    @Test
    void menuLinesFindTheirPlaceInUncleanedLore() {
        // Glyphs, hard spaces and trailing blanks are gone from menu lore but not from the tooltip.
        var lines = new ArrayList<>(List.of("Event", "Starts in: 44h", "        ", "gain 1\ue021 Sea\u00a0Creature Chance"));
        LoreSplice.insertMenuLines(lines, List.of("Starts in: 44h", "", "gain 1 Sea Creature Chance"),
                List.of(new Tooltips.MenuLine(0, new TooltipLine("Start", TooltipLine.GRAY))), s -> s, TooltipLine::text);
        assertEquals("Start", lines.get(2));
        assertEquals(5, lines.size());
    }

    @Test
    void hiddenMenuLinesGoAndAddedOnesKeepTheirPlace() {
        var lore = List.of("Order amount: 50x", "", "Vendors:", "10x Ann", "", "By: Me");
        var hidden = new java.util.BitSet();
        hidden.set(2, 6);
        var age = new Tooltips.MenuLine(0, new TooltipLine("Age", TooltipLine.GRAY));
        var last = new Tooltips.MenuLine(5, new TooltipLine("Last", TooltipLine.GRAY));
        var lines = new ArrayList<>(List.of("BUY Wheat"));
        lines.addAll(lore);
        lines.add("tail");
        LoreSplice.menuLines(lines, lore, List.of(age, last), hidden, s -> s, TooltipLine::text);
        assertEquals(List.of("BUY Wheat", "Order amount: 50x", "Age", "", "Last", "tail"), lines);
        var other = new ArrayList<>(List.of("BUY Wheat", "Something else"));
        LoreSplice.menuLines(other, lore, List.of(), hidden, s -> s, TooltipLine::text);
        assertEquals(2, other.size(), "unknown lore stays whole");
    }

    @Test
    void exactMatchAfterTitleAndReverseSplice() {
        var lines = new ArrayList<>(List.of("a", "a", "b", "c", "tail"));
        var lore = List.of("a", "b", "c");
        assertEquals(1, LoreSplice.locate(lines, lore));
        assertEquals(-1, LoreSplice.locate(lines, List.of("a", "a")));
        assertEquals(-1, LoreSplice.locate(lines, List.of("a", "changed")));
        assertEquals(-1, LoreSplice.locate(lines.subList(0, 3), lore));
        assertEquals(-1, LoreSplice.locate(lines, List.of()));
        var line = LoreLine.of(new LoreSpan("x", 0, false), new LoreSpan("y", 1, true));
        assertTrue(LoreSplice.apply(lines, 1, List.of(
                new LoreEdit(0, 2, List.of(LoreLine.original(2))),
                new LoreEdit(2, 3, List.of(line, line)),
                new LoreEdit(3, 3, List.of(LoreLine.original(0)))), lore::get, LoreLine::plain));
        assertEquals(List.of("a", "c", "xy", "xy", "a", "tail"), lines);
    }
}
