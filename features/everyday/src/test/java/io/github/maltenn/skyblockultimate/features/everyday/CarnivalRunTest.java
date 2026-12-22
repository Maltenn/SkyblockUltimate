package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CarnivalRunTest {
    @Test void startsRestartsAndEnds() {
        var r = new CarnivalRun();
        r.start(CarnivalGame.SHOOT,0);
        assertFalse(r.sidebar(List.of("Zombie Shootout","Score: 2,300 (+120)","Time Left: 1:05"),10));
        assertEquals(2300,r.score);
        assertEquals(65,r.time);
        r.start(CarnivalGame.SHOOT,20);
        assertEquals(0,r.score);
        assertTrue(r.end(CarnivalGame.SHOOT,30));
        assertFalse(r.end(CarnivalGame.SHOOT,40));
        assertTrue(r.sidebar(List.of("Catch a Fish","Time Left: 45s"),50));
        assertEquals(45,r.time);
        r.sidebar(List.of(),60);
        assertFalse(r.timeout(3059));
        assertTrue(r.timeout(3060));
        r.sidebar(List.of("Fruit Digging"),3100);
        r.leave();
        assertFalse(r.timeout(9000));
        assertEquals(CarnivalRun.State.IDLE,r.state);
    }
}
