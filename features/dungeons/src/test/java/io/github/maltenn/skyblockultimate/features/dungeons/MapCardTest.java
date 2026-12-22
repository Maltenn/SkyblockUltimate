package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.ui.Element;

class MapCardTest {
    @Test void quiet() {
        assertSame(Element.EMPTY, MapCard.render(null));
    }

    @Test void noLegendOrUnopenedCellsWhenDisabled() {
        var grid = new MapFixtures().tile(0, GREEN).tile(1, 85).decode();
        var card = MapCard.render(new MapCard(grid, new MapMarks(List.of(), false), 0, "↑",
                new MapCard.Options(6, false, true, false, true, false, true)));
        assertFalse(card.toString().contains("Entrance"));
        assertFalse(card.toString().contains("?"));
        assertFalse(card.toString().contains("↑"));
    }

    @Test void legendOnlyForPresentKinds() {
        String card = MapCard.preview().toString();
        assertTrue(card.contains("Entrance"));
        assertTrue(card.contains("Puzzle"));
        assertFalse(card.contains("Trap"));
        assertFalse(card.contains("0 rooms"));
    }
}
