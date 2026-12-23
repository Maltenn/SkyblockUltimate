package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.*;
import org.junit.jupiter.api.Test;

class TabSectionsTest {
    private final TabSections parser = new TabSections();

    private List<TabSections.Section> read(String... headers) {
        var widgets = Arrays.stream(headers).map(h ->
                new TabWidget(h.split("[:(]")[0].strip(), h, List.of(), !h.startsWith("Moonlit"))).toList();
        return parser.read(new TabList(List.of("Player"), widgets, List.of("Footer")), true);
    }

    @Test
    void unknownDuplicatesAndKeys() {
        var result = read("Advertisement:", "Moonlit Rites:", "Moonlit Rites: x", "Jacob's Contest:", "Moonglade Beacon:");
        assertEquals(List.of("moonlit_rites", "moonlit_rites_2", "jacobs_contest", "moonglade_beacon"),
                result.stream().map(TabSections.Section::key).toList());
        assertEquals(2, parser.unknown());
        assertSame(result.getFirst(), read("Moonlit Rites:", "Moonlit Rites: y").getFirst());
        assertEquals("section_2x_powder", TabSections.key("2x Powder"));
    }

    @Test
    void timerRequiresAdjacentEvent() {
        var result = read("Mining Event: Goblin Raid", "Ends in: 5m 30s", "Event: x", "Ends In: 27h",
                "Skills: Farming 50: 23.4%", "Ends in: 5m");
        assertEquals(4, result.size());
        assertEquals(List.of("Ends in: 5m 30s"), result.getFirst().lines());
        assertEquals(List.of("Ends In: 27h"), result.get(1).lines());
        assertEquals("Farming 50: 23.4%", result.get(2).value());
        assertEquals("ends_in", result.getLast().key());
    }

    @Test
    void groupsFollowTabOrderAndKeepMembers() {
        assertEquals(List.of("Bank: 2M", "Profile: Apple"), read("Bank: 2M", "Profile: Apple").getLast().lines());
        assertEquals(3, read("Pest Traps: 2/3", "Full Traps: None", "No Bait: None").getLast().members().size());
        assertEquals("group_area", read("Area: Hub", "Server: mini1").getLast().key());
        assertEquals("group_pet", read("Kat: x").getLast().key());
        var party = read("Party (4)", "Dungeon Player 1:", "Dungeon Player 2:", "Dungeon Player 3:",
                "Dungeon Player 4:", "Dungeon Player 5:");
        assertEquals("4", party.getFirst().value());
        assertEquals(5, party.getLast().members().size());
        assertEquals(7, party.size());
    }

    @Test
    void aCorrectedPatternReadsKnownNamesAgain() {
        assertEquals(1, read("Kitchen Sink: x").size());
        try {
            TextPattern.applyRemote(Map.of(TabSectionPatterns.NEVER.key(),
                    new PatternOverride("Kitchen Sink", List.of("Kitchen Sink"))), ignored -> false);
            assertEquals(List.of(), read("Kitchen Sink: x"));
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        assertEquals(1, read("Kitchen Sink: x").size());
    }
}
