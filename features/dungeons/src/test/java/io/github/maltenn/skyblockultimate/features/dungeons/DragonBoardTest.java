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
        assertFalse(board.statue(new Vec3(32, 22, 60), 100));
        assertTrue(board.statue(new Vec3(32, 18, 59), 100));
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

    private DragonBoard.Priority pick(String side) { return pick(side, OptionalDouble.of(30)); }

    private DragonBoard.Priority pick(String side, OptionalDouble power) {
        return board.priority(new DragonBoard.Choice(order("", TOGETHER), order("", SPLIT), side, 10, 22, 19), power);
    }

    /** Every pair, as both teams read it: bers side from Orange, arch side from Purple (OdinLegacy DragonPriority.kt). */
    @Test void teamsNeverShareADragonInASplit() {
        for (var a : DragonKind.ALL) for (var b : DragonKind.ALL) {
            if (a == b) continue;
            var pair = new DragonBoard();
            pair.spawn(a, 0);
            pair.spawn(b, 3);
            var choice = new DragonBoard.Choice(order("", TOGETHER), order("", SPLIT), "first", 10, 22, 19);
            var other = new DragonBoard.Choice(choice.together(), choice.split(), "second", 10, 22, 19);
            var first = pair.priority(choice, OptionalDouble.of(22));
            var second = pair.priority(other, OptionalDouble.of(22));
            assertTrue(first.split() && second.split());
            assertNotEquals(first.kind(), second.kind());
            var weak = pair.priority(choice, OptionalDouble.of(5));
            assertFalse(weak.split());
            assertEquals(weak, pair.priority(other, OptionalDouble.of(5)));
        }
    }

    @Test void splitAndDanger() {
        board.spawn(ORANGE, 0);
        board.spawn(RED, 4);
        assertEquals(ORANGE, pick("first").kind());
        assertEquals(RED, pick("second").kind());
        assertEquals(RED, pick("none").kind());
        assertEquals(RED, pick("first", OptionalDouble.of(21.5)).kind());
        assertEquals(ORANGE, pick("first", OptionalDouble.empty()).kind());
        board.tick(104);
        board.spawn(PURPLE, 120);
        board.spawn(GREEN, 122);
        assertEquals(GREEN, pick("first", OptionalDouble.of(19)).kind());
        assertEquals(PURPLE, pick("second", OptionalDouble.of(19)).kind());
        assertEquals(PURPLE, pick("first", OptionalDouble.of(18)).kind());
        board.tick(222);
        board.spawn(BLUE, 250);
        assertFalse(pick("second").split());
        assertEquals(BLUE, pick("second").kind());
        assertTrue(board.danger());
        assertEquals(List.of(GREEN, RED, ORANGE, BLUE, PURPLE), order("green unknown GREEN", TOGETHER));
    }

    @Test void statueBeforeDeathStillTimesTheKill() {
        board.spawn(RED, 0);
        body(100, 100);
        board.changes.clear();
        board.statue(RED.statue, 139);
        assertTrue(board.order.isEmpty(), "off the board at once");
        assertTrue(board.changes.isEmpty(), "the kill waits for the body");
        body(60, 140);
        assertTrue(board.order.isEmpty());
        body(0, 142);
        var kill = board.changes.remove();
        assertTrue(kill.real());
        assertEquals(2.1, kill.seconds());
        assertEquals(new DragonBoard.Verdict(RED, true), board.verdicts.remove());
        board.tick(500);
        assertTrue(board.changes.isEmpty());
        assertTrue(board.verdicts.isEmpty());
    }

    @Test void statueWithoutDeathGivesNoTime() {
        board.spawn(RED, 0);
        body(100, 100);
        board.changes.clear();
        board.statue(RED.statue, 139);
        board.tick(139 + DragonBoard.SETTLE);
        assertFalse(board.changes.remove().real());
    }

    @Test void missedStatueIsToldOnlyOnceStatuesAreKnownToWork() {
        board.spawn(RED, 0);
        body(100, 100);
        body(0, 140);
        board.tick(400);
        assertTrue(board.verdicts.isEmpty());
        board.statue(BLUE.statue, 410);
        board.verdicts.clear();
        board.spawn(RED, 420);
        board.bodies(List.of(new BodySeen(43, DragonBoard.TYPE, "", RED.spawn, RED.box,
                OptionalDouble.of(0.5), OptionalDouble.empty())), 520);
        board.confirmed(43, 560);
        board.tick(599);
        assertTrue(board.verdicts.isEmpty());
        board.tick(600);
        assertEquals(new DragonBoard.Verdict(RED, false), board.verdicts.remove());
        assertEquals(1, board.done());
    }

    @Test void kingAdmitsAKillWhenTheStatueWasNotSeen() {
        board.spawn(RED, 0);
        body(100, 100);
        body(0, 140);
        board.admitted(150);
        assertEquals(1, board.done());
        board.statue(RED.statue, 155);
        assertEquals(1, board.done());
        // The line for a kill already counted never counts another one.
        board.statue(BLUE.statue, 170);
        board.spawn(RED, 200);
        board.admitted(210);
        assertEquals(2, board.done());
    }

    @Test void unseenKillDoesNotBlockTheNextSpawn() {
        board.spawn(RED, 0);
        board.tick(100);
        assertNull(board.spawn(RED, 110), "late flames of the same spawn");
        assertNotNull(board.spawn(RED, 700));
        assertEquals(1, board.order.size());
        assertEquals(DragonBoard.State.SPAWNING, board.get(RED).state);
    }

    @Test void returningDragonKeepsItsColour() {
        board.spawn(RED, 0);
        body(100, 100);
        board.bodies(List.of(), 160);
        assertTrue(board.order.isEmpty());
        board.bodies(List.of(new BodySeen(42, DragonBoard.TYPE, "", BLUE.spawn, BLUE.box,
                OptionalDouble.of(50), OptionalDouble.empty())), 200);
        assertEquals(List.of(RED), board.order);
    }

    @Test void ghostDragonsDoNotCountAsAlive() {
        board.spawn(RED, 0);
        body(100, 100);
        board.spawn(BLUE, 0);
        board.tick(101);
        for (int now = 102; now < 260; now += 2) body(100, now);
        assertEquals(1, board.count(DragonBoard.State.ALIVE));
    }
}
