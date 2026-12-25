package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PauseCommandTest {
    private final Kernel kernel = new Kernel(List.of(), (id, where, error) -> { throw new AssertionError(error); });

    private String type(String text) {
        return PauseCommand.run(kernel.settings(), text);
    }

    @Test
    void switchesAndTakesMinutes() {
        assertEquals("Not paused", type("off"));
        assertEquals("Paused. /sbu pause resumes", type(""));
        assertTrue(kernel.pause().paused());
        assertEquals("Resumed", type(""));
        assertFalse(kernel.pause().paused());
        assertEquals("Paused for 15 min", type("15"));
        assertEquals("Paused for 30 min", type("30"));
        assertEquals(30, kernel.settings().get(PauseGate.MINUTES));
        assertEquals("Resumed", type("OFF"));
    }

    @Test
    void wrongMinutesChangeNothing() {
        for (String text : List.of("241", "-1", "soon")) {
            assertEquals("Minutes go from 1 to 240, for example /sbu pause 15", type(text));
            assertFalse(kernel.pause().paused());
            assertEquals(0, kernel.settings().get(PauseGate.MINUTES));
        }
    }
}
