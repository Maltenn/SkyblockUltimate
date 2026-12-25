package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class GardenPatternsTest {
    @TestFactory
    List<DynamicTest> examplesByKey() throws IllegalAccessException {
        var tests = new ArrayList<DynamicTest>();
        for (var owner : List.of(GardenPatterns.class, SprayPatterns.class, PlotCostPatterns.class, GreenhousePatterns.class,
                ShopPatterns.class, ContestPacePatterns.class, ContestCalendarPatterns.class,
                MutationPatterns.class, ChipPatterns.class,
                PestLootPatterns.class, PlotBook.class, PestFinder.class, RancherSign.class, VisitorOffer.class, ComposterLevels.class)) {
            for (var field : owner.getDeclaredFields()) {
                if (field.getType() != TextPattern.class) continue;
                field.setAccessible(true);
                var pattern = (TextPattern) field.get(null);
                tests.add(DynamicTest.dynamicTest(pattern.key().toString(), () -> {
                    for (String example : pattern.examples()) {
                        assertTrue(pattern.compiled().matcher(example).matches(), example);
                        pattern.anchor().ifPresent(anchor -> assertTrue(example.contains(anchor)));
                    }
                }));
            }
        }
        return tests;
    }

    @Test
    void stripsPestCountsOnlyFromSidebarNames() {
        var area = SprayPatterns.PLOT.compiled().matcher("Plot - 22a  x8");
        assertTrue(area.matches());
        assertEquals("22a", area.group("plot"));
        var menu = SprayPatterns.MENU_PLOT.compiled().matcher("Plot - Farm x2");
        assertTrue(menu.matches());
        assertEquals("Farm x2", menu.group("plot"));
    }

    @Test
    void emptyTrapsNeverTriggerWarnings() {
        assertEquals("", Pests.trapList("None"));
        assertEquals("#2, #3", Pests.trapList("#2, #3"));
    }

    @Test
    void readsDurationsAndSkipsOtherRows() {
        assertEquals(97120, GardenTab.seconds("1d 2h 58m 40s").orElseThrow());
        assertTrue(GardenTab.seconds("Queue Full!").isEmpty());
        assertTrue(GardenTab.seconds("99999999999999999999h").isEmpty());
        assertEquals("", GardenTab.name("Next Visitor: 11m"));
        assertEquals("Madame Eleanor Q. Goldsworth III", GardenTab.name(" Madame Eleanor Q. Goldsworth III"));
        assertEquals(2000000000L, GardenTab.number("2B").orElseThrow());
    }
}
