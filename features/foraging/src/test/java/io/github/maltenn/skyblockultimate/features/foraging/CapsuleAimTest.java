package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class CapsuleAimTest {
    private static final Vec3 EYE = new Vec3(0, 65.62, 0);
    private static final Vec3 AHEAD = new Vec3(1, 0, 0);
    private final CapsuleAim aim = new CapsuleAim();

    @Test void fallsFasterWithDistance() {
        var path = aim.path(EYE, AHEAD);
        assertEquals(CapsuleAim.REACH + 1, path.size());
        assertEquals(65.42, path.getFirst().y(), 1e-9);
        for (int i = 2; i < path.size(); i++) {
            assertTrue(path.get(i).y() < path.get(i - 1).y());
            assertTrue(path.get(i - 1).y() - path.get(i).y() >= path.get(i - 2).y() - path.get(i - 1).y());
        }
        assertEquals(aim.drops().get(30), EYE.y() - path.get(30).y(), 1e-9);
    }

    @Test void firstBoxBeforeTheWall() {
        var path = aim.path(EYE, AHEAD);
        var near = Box.around(path.get(10).add(0, -.5, 0), 1, 1);
        var far = Box.around(path.get(20).add(0, -.5, 0), 1, 1);
        var hit = aim.first(EYE, AHEAD, 50, List.of(far, near)).orElseThrow();
        assertEquals(1, hit.index());
        assertEquals(9.5, hit.along(), .3);
        assertTrue(aim.first(EYE, AHEAD, 9, List.of(far, near)).isEmpty());
        assertTrue(aim.first(EYE, new Vec3(-1, 0, 0), 50, List.of(far, near)).isEmpty());
    }

    @Test void learnsFromOwnThrows() {
        // A capsule that really falls 1.4 times as fast as the estimate.
        for (int i = 0; i < 5; i++) {
            assertFalse(aim.learned());
            assertEquals(1, aim.factor());
            int along = 10 + 5 * i;
            double fall = new CapsuleAim().drops().get(along) - .2;
            aim.learn(CapsuleAim.measure(EYE, AHEAD, new Vec3(along, EYE.y() - .2 - 1.4 * fall, .1)).orElseThrow());
        }
        assertEquals(1.4, aim.factor(), .001);
        assertEquals(.2 + 1.4 * (new CapsuleAim().drops().get(20) - .2), aim.drops().get(20), .01);
        var restored = new CapsuleAim();
        restored.decode(aim.encode());
        assertEquals(1.4, restored.factor(), .001);
        restored.decode("");
        assertEquals(1, restored.factor());
        restored.decode("900,x,1,99999999999");
        assertEquals("900", restored.encode());
        for (int i = 0; i < 40; i++) aim.learn(1);
        assertEquals(30, aim.encode().split(",").length);
    }

    @Test void ignoresWhatIsNotTheThrow() {
        double y = EYE.y() - aim.drops().get(20);
        assertTrue(CapsuleAim.measure(EYE, AHEAD, new Vec3(20, y, 0)).isPresent());
        assertTrue(CapsuleAim.measure(EYE, AHEAD, new Vec3(20, y, 1)).isEmpty());
        assertTrue(CapsuleAim.measure(EYE, AHEAD, new Vec3(3, y, 0)).isEmpty());
        assertTrue(CapsuleAim.measure(EYE, AHEAD, new Vec3(-20, y, 0)).isEmpty());
        assertTrue(CapsuleAim.measure(EYE, AHEAD, new Vec3(20, 90, 0)).isEmpty());
        assertTrue(CapsuleAim.measure(EYE, new Vec3(0, -1, 0), new Vec3(20, y, 0)).isEmpty());
    }
}
