package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.NodeWatch.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NodeWatchTest {
    private final NodeWatch watch = new NodeWatch();
    private final NodeFace.Hit top = hit(0);

    private static NodeFace.Hit hit(int x) { return new NodeFace.Hit(x, 1, 2, NodeFace.Face.UP); }

    private void send(NodeFace.Hit hit, int portal, int witch, long now) {
        for (int i = 0; i < portal; i++) watch.particle(PORTAL, hit, now);
        for (int i = 0; i < witch; i++) watch.particle(WITCH, hit, now);
    }

    @Test
    void fiveOfEachAcrossFacesAndNoTimerRenewal() {
        send(top, 8, 0, 0);
        send(hit(1), 4, 5, 0);
        assertTrue(watch.confirmed(0).isEmpty());
        send(top, 0, 4, 1);
        assertTrue(watch.confirmed(1).isEmpty());
        var side = new NodeFace.Hit(0, 1, 2, NodeFace.Face.WEST);
        assertTrue(watch.particle(WITCH, side, 2));
        assertFalse(watch.particle(WITCH, side, 3));
        assertEquals(2, watch.confirmed(3).getFirst().faces().size());
        assertEquals(3, watch.confirmed(5002).getFirst().lastConfirmation());
        assertTrue(watch.confirmed(5003).isEmpty());
    }

    @Test
    void windowNeighboursRemovalAndCap() {
        send(top, 5, 0, 0);
        send(top, 0, 5, 3001);
        assertTrue(watch.confirmed(3001).isEmpty());
        send(top, 5, 0, 3002);
        send(hit(1), 5, 5, 3002);
        assertEquals(2, watch.confirmed(3002).size());
        for (int x = 2; x <= 256; x++) send(hit(x), 5, 5, 3003);
        assertEquals(256, watch.confirmed(3003).size());
        assertFalse(watch.remove(top.corner()));
        assertTrue(watch.remove(hit(1).corner()));
        watch.clear();
        assertTrue(watch.confirmed(3004).isEmpty());
    }
}
