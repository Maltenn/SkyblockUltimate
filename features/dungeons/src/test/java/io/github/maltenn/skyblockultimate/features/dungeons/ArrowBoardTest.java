package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowBoard.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ArrowBoardTest {
    static ArrowBoard grid(String... lines) {
        var frames = new ArrayList<FramedItem>();
        for (int row = 0; row < lines.length; row++) {
            for (int col = 0; col < lines[row].length(); col++) {
                char cell = lines[row].charAt(col);
                if (cell == '.') continue;
                frames.add(new FramedItem(row * 5 + col, cell == 'S' ? START : cell == 'E' ? END : ARROW,
                        Character.digit(cell, 10), new Vec3(col, 70 - row, 0), "south"));
            }
        }
        return read(frames, Optional.empty()).orElseThrow();
    }

    private List<FramedItem> wall(String facing, Vec3 start, int dx, int dz) {
        return List.of(new FramedItem(1, START, 0, start, facing),
                new FramedItem(2, ARROW, 6, start.add(dx, 0, dz), facing),
                new FramedItem(3, END, 0, start.add(dx, -1, dz), facing));
    }

    @Test
    void viewerRightAndLabelOffset() {
        var origin = new Vec3(0, 0, 0);
        for (var group : List.of(wall("north", origin, -1, 0), wall("south", origin, 1, 0),
                wall("east", origin, 0, -1), wall("west", origin, 0, 1))) {
            var board = read(group, Optional.empty()).orElseThrow();
            assertTrue(board.layout().startsWith("SA....E"));
            assertEquals(group.get(1), board.arrows().get(1));
            var offset = group.get(1).block();
            assertEquals(offset.add(.5 - .2 * offset.z(), .5, .5 + .2 * offset.x()), board.labelPos(0, 1));
            assertEquals(new Vec3(.5 - .2 * offset.z(), -.5, .5 + .2 * offset.x()), board.labelPos(1, 0));
        }
    }

    @Test
    void nearestValidWallOnly() {
        var here = new Vec3(0, 70, 0);
        var far = here.add(0, 0, 20);
        var frames = new ArrayList<>(wall("north", far, -1, 0));
        frames.addAll(wall("north", here, -1, 0));
        frames.add(new FramedItem(8, ARROW, 0, here.add(12, 0, 1), "north"));
        assertEquals(here.add(-1, 0, 0), read(frames, Optional.of(here)).orElseThrow().arrows().get(1).block());
        assertEquals(far.add(-1, 0, 0), read(frames, Optional.of(far)).orElseThrow().arrows().get(1).block());
        assertTrue(read(List.of(frames.getLast()), Optional.empty()).isEmpty());
        assertTrue(read(wall("up", here, 1, 0), Optional.empty()).isEmpty());
        assertTrue(read(wall("south", here, 5, 0), Optional.empty()).isEmpty());
    }
}
