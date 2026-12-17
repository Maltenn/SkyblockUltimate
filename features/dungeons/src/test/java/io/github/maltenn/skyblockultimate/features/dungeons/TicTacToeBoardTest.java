package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeBoard.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeBoard.Turn.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.MapFrame;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TicTacToeBoardTest {
    private final List<MapFrame> frames = new ArrayList<>();
    private final List<Vec3> buttons = new ArrayList<>();
    private final Optional<Vec3> player = Optional.of(new Vec3(-2, 64, 5));

    private void wall(String marks, boolean fixedX, int offset) {
        for (int i = 0; i < marks.length(); i++) {
            var p = new Vec3(fixedX ? offset : i % 3, 66 - i / 3, fixedX ? i % 3 : offset);
            if (marks.charAt(i) == '.') {
                buttons.add(p);
            } else {
                frames.add(new MapFrame(i, "map:" + marks.charAt(i), p));
            }
        }
    }

    private Read board(String marks) {
        frames.clear();
        buttons.clear();
        wall(marks, false, 0);
        return read(frames, buttons, player).orElseThrow();
    }

    @Test
    void bothPlanesAndFrameWinsOverlap() {
        for (boolean fixed : List.of(true, false)) {
            frames.clear();
            buttons.clear();
            wall("a........", fixed, 0);
            assertEquals(8, buttons.size());
            buttons.add(frames.getFirst().block());
            var b = read(frames, buttons, player).orElseThrow();
            assertEquals(YOUR_MOVE, b.turn());
            assertEquals(THEIRS, b.cells().getFirst());
            assertEquals(8, b.cells().stream().filter(c -> c == EMPTY).count());
            assertEquals(new Vec3(fixed ? 0 : 2, 64, fixed ? 2 : 0), b.blocks().getLast());
        }
    }

    @Test
    void countsAndAmbiguity() {
        var b = board("bab......");
        assertEquals(List.of(THEIRS, MINE, THEIRS), b.cells().subList(0, 3));
        assertEquals(YOUR_MOVE, b.turn());
        assertEquals(WAITING, board("baab.....").turn());
        assertEquals(UNKNOWN, board("abc......").turn());
        assertEquals(UNKNOWN, board("aa.......").turn());
        assertEquals(UNKNOWN, board("aaab.....").turn());
    }

    @Test
    void keepsAiPictureAcrossTiesAndConflictingCounts() {
        var first = board("b........");
        var known = Map.of(first.center(), first.ai().orElseThrow());
        board("baab.....");
        var tied = read(frames, buttons, player, known).orElseThrow();
        assertEquals(WAITING, tied.turn());
        assertEquals(THEIRS, tied.cells().getFirst());
        board("baa......");
        assertEquals(UNKNOWN, read(frames, buttons, player, known).orElseThrow().turn());
    }

    @Test
    void rejectsPartialGapsExtraRowsAndBentWalls() {
        board("a........");
        buttons.removeLast();
        assertTrue(read(frames, buttons, player).isEmpty());
        for (var invalid : List.of(new Vec3(3, 64, 0), new Vec3(2, 63, 0), new Vec3(2, 64, 1))) {
            buttons.add(invalid);
            assertTrue(read(frames, buttons, player).isEmpty());
            buttons.removeLast();
        }
    }

    @Test
    void nearestValidClusterWins() {
        wall("b........", false, -15);
        wall("a........", false, 0);
        assertEquals("map:a", read(frames, buttons, player).orElseThrow().ai().orElseThrow());
    }

    @Test
    void mirror() {
        var front = board("a........");
        var back = read(frames, buttons, Optional.of(new Vec3(0, 64, -2))).orElseThrow();
        var block = frames.getFirst().block();
        assertEquals("top_left", front.name(front.blocks().indexOf(block)));
        assertEquals("top_right", back.name(back.blocks().indexOf(block)));
    }
}
