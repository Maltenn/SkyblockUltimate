package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LineMatcherTest {
    @AfterEach void undo() {
        TextPattern.applyRemote(Map.of(), ignored -> false);
    }

    @Test void oneMatcherReadsManyLines() {
        var bag = new LineMatcher(VacuumPatterns.BAG);
        assertNull(bag.of("Damage: +10"));
        assertEquals("444", bag.of("Vacuum Bag: 444 Pests").group("pests"));
        assertFalse(bag.matches("Vacuum Bag: none"));
        assertEquals("1", bag.of("Vacuum Bag: 1 Pest").group("pests"));
    }

    @Test void correctionsReachLinesAndTitles() {
        assertTrue(PestFinder.CONFIGURE_MENU.test("Configure Plots"));
        assertFalse(PestFinder.CONFIGURE_MENU.test("Plot Settings"));
        assertTrue(TextPattern.applyRemote(Map.of(
                VacuumPatterns.BAG.key(), new PatternOverride("Bagged: (?<pests>\\d+)", List.of("Bagged: 3")),
                PestFinder.CONFIGURE.key(), new PatternOverride("Plot Settings", List.of("Plot Settings"))),
                ignored -> false).isEmpty());
        // The new wording lacks the literal, and the title was already asked for.
        assertEquals("7", new LineMatcher(VacuumPatterns.BAG).of("Bagged: 7").group("pests"));
        assertTrue(PestFinder.CONFIGURE_MENU.test("Plot Settings"));
        assertFalse(PestFinder.CONFIGURE_MENU.test("Configure Plots"));
        TextPattern.applyRemote(Map.of(), ignored -> false);
        assertFalse(PestFinder.CONFIGURE_MENU.test("Plot Settings"));
    }
}
