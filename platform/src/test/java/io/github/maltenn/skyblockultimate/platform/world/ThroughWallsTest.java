package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

public class ThroughWallsTest {
    /** Shaped like Iris's: an interface with its instance behind a static method. */
    public interface FakeIris {
        boolean[] PACK = new boolean[1];

        static FakeIris getInstance() {
            return () -> PACK[0];
        }

        boolean isShaderPackInUse();
    }

    public interface OtherIris {
        static OtherIris getInstance() {
            return new OtherIris() {};
        }
    }

    public interface BrokenIris {
        static BrokenIris getInstance() {
            return () -> {
                throw new IllegalStateException("no pipeline");
            };
        }

        boolean isShaderPackInUse();
    }

    @AfterEach
    void askIrisAgain() {
        ThroughWalls.ask(null);
    }

    @Test
    void withoutIrisTheGameDecides() {
        assertFalse(ThroughWalls.ownDepth(false));
        assertTrue(ThroughWalls.ownDepth(true));
    }

    @Test
    void followsThePackAsItIsSwitched() throws ReflectiveOperationException {
        ThroughWalls.ask(ThroughWalls.question(FakeIris.class.getName()));
        FakeIris.PACK[0] = false;
        assertFalse(ThroughWalls.ownDepth(false));
        FakeIris.PACK[0] = true;
        assertTrue(ThroughWalls.ownDepth(false));
        FakeIris.PACK[0] = false;
        assertFalse(ThroughWalls.ownDepth(false));
        assertTrue(ThroughWalls.ownDepth(true));
    }

    @Test
    void anotherApiIsNotUsed() {
        assertThrows(NoSuchMethodException.class, () -> ThroughWalls.question(OtherIris.class.getName()));
    }

    @Test
    void aFailureLeavesTheGamesOwnWayForGood() throws ReflectiveOperationException {
        var broken = ThroughWalls.question(BrokenIris.class.getName());
        int[] asked = new int[1];
        ThroughWalls.ask(() -> {
            asked[0]++;
            return broken.getAsBoolean();
        });
        assertFalse(ThroughWalls.ownDepth(false));
        assertFalse(ThroughWalls.ownDepth(false));
        assertTrue(ThroughWalls.ownDepth(true));
        assertEquals(1, asked[0]);
    }
}
