package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatRoomTest {
    private static int lines(Rect... cards) {
        return ChatRoom.lines(6, 200, 213, 12, List.of(cards));
    }

    @Test
    void aChatWithRoomKeepsThePlayersLines() {
        assertEquals(6, lines());
        assertEquals(6, lines(new Rect(4, 4, 120, 60)));
    }

    @Test
    void aCardAboveTheChatTakesLinesFromIt() {
        // 200 - 4 - 150 leaves 46: three lines of 12.
        assertEquals(3, lines(new Rect(4, 100, 120, 50)));
        assertEquals(4, lines(new Rect(4, 4, 120, 50), new Rect(4, 100, 120, 45)));
    }

    @Test
    void aCardOnTheRightOrOnTheChatItselfDoesNot() {
        assertEquals(6, lines(new Rect(300, 100, 120, 50)));
        assertEquals(6, lines(new Rect(4, 150, 120, 40)));
        assertEquals(6, lines(new Rect(4, 100, 0, 0)));
    }
}
