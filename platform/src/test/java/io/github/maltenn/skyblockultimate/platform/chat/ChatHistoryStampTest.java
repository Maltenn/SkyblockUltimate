package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryEntry;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatHistoryStampTest {
    @Test
    void equalMessagesHaveIndependentArrivalTimesAcrossSnapshotAndRestore() {
        var first = ChatHistory.restoreMessage(new ChatHistoryEntry(101, "server", "", "", "hi"), 1, JsonOps.INSTANCE);
        var next = ChatHistory.restoreMessage(new ChatHistoryEntry(102, "server", "", "", "hi"), 1, JsonOps.INSTANCE);
        assertEquals(first, next);
        assertNotSame(first, next);
        ChatHistory.arriving(first);
        ChatHistory.arriving(next);
        assertEquals(101, ChatHistory.stamp(first));
        var saved = ChatHistory.snapshotEntry(next, 999, "");
        assertEquals(102, saved.epochMs());
        var restored = ChatHistory.restoreMessage(saved, 2, JsonOps.INSTANCE);
        assertEquals(102, ChatHistory.stamp(restored));
        ChatHistory.prune(List.of(next));
        assertEquals(-1, ChatHistory.stamp(first));
        assertEquals(102, ChatHistory.stamp(next));
        ChatHistory.prune(List.of());
    }
}
