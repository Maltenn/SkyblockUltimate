package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DragonKind.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DragonBoardTest {
    private final DragonBoard board = new DragonBoard();

    private void body(double health, double now) {
        board.bodies(List.of(new BodySeen(42, DragonBoard.TYPE, "", RED.spawn, RED.box,
                OptionalDouble.of(health), OptionalDouble.empty())), now);
    }

    @Test void timed() {
        board.spawn(RED, 0);
        assertNull(board.spawn(RED, 20));
        board.tick(99);
        assertEquals(DragonBoard.State.SPAWNING, board.get(RED).state);
        board.tick(100);
        assertEquals(100, board.get(RED).aliveSince);
        board.statue(new Vec3(32, 22, 59));
        assertTrue(board.order.isEmpty());
        assertFalse(board.changes.remove().real());
        assertFalse(board.changes.remove().real());
        body(10, 101);
        assertTrue(Double.isNaN(board.get(RED).aliveSince));
        board.bodies(List.of(), 150);
        assertFalse(board.order.isEmpty());
        board.bodies(List.of(), 151);
        assertFalse(board.changes.remove().real());
    }

    @Test void early() {
        board.spawn(RED, 0);
        body(100, 96);
        body(60, 100);
        assertEquals(100, board.get(RED).topHealth);
        assertEquals(96, board.get(RED).aliveSince);
        body(0, 136);
        board.changes.remove();
        var kill = board.changes.remove();
        assertTrue(kill.real());
        assertEquals(2, kill.seconds());
    }

    private DragonBoard.Priority pick(String side) {
        return board.priority(new DragonBoard.Choice(order(DEFAULT), side, 10));
    }

    @Test void splitAndDanger() {
        board.spawn(GREEN, 0);
        board.spawn(PURPLE, 10);
        assertEquals(PURPLE, pick("first").kind());
        assertEquals(GREEN, pick("second").kind());
        assertEquals(GREEN, pick("none").kind());
        board.tick(110);
        board.spawn(RED, 120);
        board.spawn(ORANGE, 140);
        assertFalse(pick("second").split());
        assertEquals(RED, pick("second").kind());
        board.tick(240);
        board.spawn(BLUE, 250);
        assertTrue(board.danger());
        assertEquals(List.of(GREEN, RED, ORANGE, BLUE, PURPLE), order("green unknown GREEN"));
    }
}
