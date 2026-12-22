package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MapDecoderTest {
    @Test void colorsAndChecks() {
        var f = new MapFixtures();
        int i = 0;
        for (int color : new int[]{30, 63, 66, 62, 74, 82, 18, 85}) f.tile(i++, color);
        f.check(1, WHITE).check(2, GREEN).check(3, RED).check(7, BLACK);
        f.fill(31, 11, 5, 2, RED);
        var grid = f.decode();
        assertEquals(List.of(Kind.values()), grid.rooms().stream().map(MapRoom::kind).toList());
        assertEquals(List.of(State.DISCOVERED, State.WHITE, State.GREEN, State.FAILED, State.DISCOVERED,
                State.DISCOVERED, State.DISCOVERED, State.UNOPENED), grid.rooms().stream().map(MapRoom::state).toList());
    }

    @Test void shapes() {
        var line = new MapFixtures().fill(5, 5, 76, 16, 63);
        assertEquals(4, line.decode().rooms().getFirst().tiles().size());
        var square = new MapFixtures().fill(5, 5, 36, 36, 63);
        assertEquals(4, square.decode().rooms().getFirst().tiles().size());
        square.fill(21, 21, 20, 20, 0);
        assertEquals(3, square.decode().rooms().getFirst().tiles().size());
    }

    @Test void doorsAndJoin() {
        var f = new MapFixtures();
        for (int i = 0; i < 6; i++) f.tile(i, 63);
        var g = f.fill(21, 12, 4, 3, BLACK).fill(41, 12, 4, 3, RED).fill(61, 12, 4, 3, 63)
                .fill(81, 5, 4, 16, 63).fill(101, 12, 4, 3, 82).decode();
        assertEquals(Map.of(0, Edge.WITHER, 2, Edge.BLOOD, 4, Edge.NORMAL, 6, Edge.JOIN, 8, Edge.FAIRY), g.edges());
        assertEquals(5, g.rooms().size());
    }
}
