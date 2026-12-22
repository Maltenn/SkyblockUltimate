package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class LightsBoardTest {
    private final Vec3 eyes = new Vec3(0, 0, 0);
    private final List<Vec3> six = List.of(eyes.add(2, 0, 0), eyes.add(2, 0, 2), eyes.add(2, 0, 4),
            eyes.add(2, 3, 0), eyes.add(2, 3, 2), eyes.add(2, 3, 4));
    private final LightsBoard board = new LightsBoard();

    @Test
    void nearestPlaneWithoutSectionLevers() {
        assertTrue(LightsBoard.nearest(eyes, six.subList(0, 3), List.of()).isEmpty());
        var both = new ArrayList<>(six.stream().map(p -> p.add(5, 0, 0)).toList());
        both.addAll(six);
        assertEquals(Set.copyOf(six), LightsBoard.nearest(eyes, both, List.of()));
        var tags = List.of(new NameTag(1, "Not Activated", six.getFirst().add(0, 1, 0)));
        var group = LightsBoard.nearest(eyes, both, tags);
        assertFalse(group.contains(six.getFirst()));
        assertEquals(4, group.size());
        assertTrue(LightsBoard.nearest(eyes.add(-7, 0, 0), both, tags).isEmpty());
    }

    @Test
    void knownOnlyAndStableForOneSecond() {
        board.read(eyes, six, List.of(), p -> Optional.empty(), 0);
        assertFalse(board.visible(0));
        board.read(eyes, six, List.of(), p -> p.y() == 0 ? Optional.empty() : Optional.of(false), 100);
        assertEquals(3, board.left().size());
        board.read(eyes, six, List.of(), p -> Optional.of(true), 300);
        board.tick(1299);
        assertFalse(board.finished());
        board.tick(1300);
        assertEquals("levers", board.takeCompletion().how());
        assertFalse(board.visible(4300));
    }

    @Test
    void leavingCancelsAndTagsCanFinish() {
        board.read(eyes, six, List.of(), p -> Optional.of(true), 0);
        board.read(eyes.add(-7, 0, 0), six, List.of(), p -> Optional.of(true), 400);
        board.tick(1400);
        assertFalse(board.visible(1400));
        assertFalse(board.finished());
        board.read(eyes, six, List.of(), p -> Optional.of(false), 1500);
        board.read(eyes, six, List.of(new NameTag(1, "Active", eyes)), p -> Optional.of(false), 1600);
        assertEquals("tag", board.takeCompletion().how());
    }
}
