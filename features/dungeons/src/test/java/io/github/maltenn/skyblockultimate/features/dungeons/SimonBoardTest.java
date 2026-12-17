package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

class SimonBoardTest {
    @Test
    void firstButtonInsideSpan() {
        var board = new SimonBoard();
        board.flash(new Vec3(0,0,0));
        board.flash(new Vec3(0,3,3));
        assertTrue(board.button(new Vec3(-1,1,1)));
        assertEquals(new Vec3(-1,0,0), board.normal());
    }

    @Test
    void fromEverySide() {
        for (var n : List.of(new Vec3(0,0,1), new Vec3(0,0,-1), new Vec3(1,0,0), new Vec3(-1,0,0))) {
            var board = new SimonBoard();
            var a = new Vec3(0,0,0);
            var d = a.add(3*n.z(), -3, -3*n.x());
            assertTrue(board.flash(a));
            assertTrue(board.flash(d));
            assertEquals("", board.name(a));
            assertFalse(board.flash(a.add(n.x(),0,n.z())));
            assertFalse(board.flash(a.add(0,-4,0)));
            assertEquals(2, board.stray());
            assertTrue(board.button(a.add(n.x(),0,n.z())));
            assertEquals(n, board.normal());
            assertEquals("A1", board.name(a));
            assertEquals("D4", board.name(d));
            assertEquals(Optional.of(d), board.cellOf(board.buttonOf(d)));
            assertFalse(board.start(board.buttonOf(d)));
            assertTrue(board.start(board.buttonOf(a).add(-n.z(),0,n.x())));
            assertFalse(board.start(a.add(10,0,10)));
            board.reset();
            assertFalse(board.known());
        }
    }
}
