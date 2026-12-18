package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChatHistoryLimitsTest {
    @Test void bounds() {
        assertEquals(100, ChatHistoryLimits.messages(-1));
        assertEquals(5000, ChatHistoryLimits.messages(Long.MAX_VALUE));
        assertEquals(3000, ChatHistoryLimits.lines(1000));
        assertEquals(15000, ChatHistoryLimits.lines(6000));
        assertEquals(100, ChatHistoryLimits.saved(200, 100));
        assertEquals(0, ChatHistoryLimits.saved(0, 100));
    }
}
