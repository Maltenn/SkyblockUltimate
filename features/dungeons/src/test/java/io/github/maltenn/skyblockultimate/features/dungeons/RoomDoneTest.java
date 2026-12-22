package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoomDoneTest {
    private final RoomDone done = new RoomDone();

    private static MapRoom room(int tile, State state) {
        return new MapRoom(List.of(tile), Kind.NORMAL, state, "");
    }

    private void move(int tile, long now) {
        done.move(tile, tile < 0 ? null : room(tile, State.DISCOVERED), now);
    }

    @Test void oncePerCheckEvenAcrossMisreads() {
        move(1, 0);
        var white = room(1, State.WHITE);
        var green = room(1, State.GREEN);
        done.observe(white, State.DISCOVERED);
        assertEquals(white, done.next(0));
        done.observe(white, State.DISCOVERED);
        assertNull(done.next(1));
        done.observe(green, State.WHITE);
        assertEquals(green, done.next(2));
        done.observe(green, State.WHITE);
        done.observe(white, State.GREEN);
        assertNull(done.next(3));
    }

    @Test void straightGreenCoversWhiteUntilANewRun() {
        move(1, 0);
        var green = room(1, State.GREEN);
        done.observe(green, State.DISCOVERED);
        assertEquals(green, done.next(0));
        var white = room(1, State.WHITE);
        done.observe(white, State.DISCOVERED);
        assertNull(done.next(1));
        var nextRun = new RoomDone();
        nextRun.move(1, white, 2);
        nextRun.observe(white, State.DISCOVERED);
        assertEquals(white, nextRun.next(2));
    }

    @Test void failedFairyUnopenedAndRemoteStayQuiet() {
        move(1, 0);
        done.observe(room(1, State.FAILED), State.DISCOVERED);
        done.observe(new MapRoom(List.of(1), Kind.FAIRY, State.GREEN, ""), State.DISCOVERED);
        done.observe(room(1, State.WHITE), State.UNOPENED);
        done.observe(room(2, State.GREEN), State.DISCOVERED);
        assertNull(done.next(0));
    }

    @Test void lastCellCountsAndMovingInsideDoesNotReplaceLastRoom() {
        move(4, 0);
        var big = new MapRoom(List.of(1, 2, 3), Kind.NORMAL, State.WHITE, "");
        done.move(1, big, 100);
        done.move(3, big, 200);
        done.observe(big, State.DISCOVERED);
        done.observe(room(4, State.WHITE), State.DISCOVERED);
        assertEquals(big, done.next(200));
        assertEquals(room(4, State.WHITE), done.next(200));
        assertEquals("Altar", RoomDone.name(big, Map.of(2, "Altar")));
    }

    @Test void onlyLastRoomForTwoSecondsIncludingTimeBetweenRooms() {
        move(1, 0);
        move(2, 100);
        move(-1, 200);
        move(3, 500);
        done.observe(room(1, State.WHITE), State.DISCOVERED);
        done.observe(room(2, State.WHITE), State.DISCOVERED);
        assertEquals(room(2, State.WHITE), done.next(2100));
        assertNull(done.next(2100));
        done.observe(room(2, State.GREEN), State.WHITE);
        assertNull(done.next(2300));
    }

    @Test void losingPositionDropsBothTilesAndPendingChecks() {
        move(1, 0);
        move(2, 1);
        done.observe(room(2, State.WHITE), State.DISCOVERED);
        done.clearPosition();
        move(3, 2);
        done.observe(room(1, State.WHITE), State.DISCOVERED);
        done.observe(room(2, State.GREEN), State.WHITE);
        assertNull(done.next(2));
    }

    @Test void specialRoomsCount() {
        for (Kind kind : List.of(Kind.PUZZLE, Kind.TRAP, Kind.MINIBOSS)) {
            int tile = kind.ordinal();
            move(tile, 0);
            var check = new MapRoom(List.of(tile), kind, State.WHITE, "");
            done.observe(check, State.DISCOVERED);
            assertEquals(check, done.next(0));
        }
    }
}
