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

    @Test void aSpecialRoomHasASignOnlyWithSafeColors() {
        var rooms = new ArrayList<MapRoom>();
        var tiles = new HashMap<Integer, MapRoom>();
        for (Kind kind : Kind.values()) {
            var room = new MapRoom(List.of(kind.ordinal()), kind, State.DISCOVERED, "");
            rooms.add(room);
            tiles.put(kind.ordinal(), room);
        }
        var grid = new MapDecoder(rooms, tiles, Map.of());
        var options = new MapCard.Options(10, true, true, true, true, true, true);
        String off = card(grid, options, false), on = card(grid, options, true);
        for (String sign : List.of("#", "▲", "★", "♥", "☠")) {
            assertFalse(off.contains(sign), sign);
            assertEquals(3, on.split(java.util.regex.Pattern.quote(sign), -1).length, sign + " in the room and in the legend");
        }
        assertEquals(off, MapCard.render(new MapCard(grid, new MapMarks(List.of(), false), 0, "", options)).toString());
    }

    private static String card(MapDecoder grid, MapCard.Options options, boolean symbols) {
        return MapCard.render(new MapCard(grid, new MapMarks(List.of(), false), 0, "", options, Map.of(), -1, symbols)).toString();
    }
}
