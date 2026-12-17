package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Kind;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Prompt;
import io.github.maltenn.skyblockultimate.features.everyday.PromptState.Result;
import java.util.List;
import org.junit.jupiter.api.Test;

class PromptStateTest {
    private final PromptState state = new PromptState();
    private final Prompt hunt = new Prompt(Kind.YES_NO, "Hunt?", List.of("Yes", "No"), "Hunt? [Yes] [No]");

    @Test
    void repeatKeepsDeadlineAndReplacementRestartsIt() {
        assertEquals(Result.OPENED, state.open(hunt, 100, 5000));
        assertEquals(Result.REPEAT, state.open(hunt, 3099, 5000));
        assertEquals(3, state.secondsLeft(3099));
        assertEquals(Result.REPLACED, state.open(hunt, 3100, 5000));
        assertEquals(5, state.secondsLeft(3100));
        assertFalse(state.expired(8099));
        assertEquals(1, state.secondsLeft(8099));
        assertTrue(state.expired(8100));
        assertEquals(0, state.secondsLeft(8100));
        assertEquals(hunt, state.close("expired"));
        assertNull(state.close("expired"));
    }

    @Test
    void closeOnce() {
        for (String reason : List.of("dismissed", "world_change", "disabled")) {
            state.open(hunt, 0, 30000);
            assertEquals(hunt, state.current());
            assertEquals(hunt, state.close(reason));
            assertNull(state.current());
            assertNull(state.close(reason));
        }
    }
}
