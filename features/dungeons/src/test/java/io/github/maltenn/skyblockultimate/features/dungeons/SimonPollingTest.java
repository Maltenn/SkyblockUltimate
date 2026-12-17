package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

class SimonPollingTest {
    @Test
    void edgesAndTies() {
        var board = new SimonBoard();
        var seq = new SimonSequence();
        var poll = new SimonPolling(board, seq);
        var a = new Vec3(0,0,0);
        var b = a.add(-1,0,0);
        var buttons = Set.of(a.add(0,0,-1));
        poll.update(Set.of(), Set.of(), 0);
        poll.update(Set.of(b,a), Set.of(), 1);
        poll.update(Set.of(b,a), Set.of(), 2);
        poll.update(Set.of(), buttons, 3);
        assertEquals(List.of(a,b), seq.sequence());
        assertTrue(seq.uncertain());
        assertEquals(SimonSequence.State.INPUT, seq.state());
        poll.update(Set.of(), Set.of(), 4);
        assertEquals(SimonSequence.State.SHOWING, seq.state());
        assertEquals(0, seq.stage());
    }
}
