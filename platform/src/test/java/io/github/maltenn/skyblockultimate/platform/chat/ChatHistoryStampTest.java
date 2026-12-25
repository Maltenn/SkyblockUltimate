package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryEntry;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

class ChatHistoryStampTest {
    /** Private chat is told apart by the server's words, or an icon behind the name would put it on disk. */
    @Test
    void aMarkedLineIsSavedAndRestoredWithTheServersWords() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        String line = "From [MVP+] Name: hi";
        var shown = ChatFilterHook.arriving(Component.literal(line), line, ChatFilter.Decision.insert(List.of(
                new ChatFilter.Insert(16, List.of(new ChatFilter.Span(" ♲", 0xAAAAAA, false)), Optional.empty()))));
        assertEquals("From [MVP+] Name ♲: hi", shown.getString());
        String json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, shown).getOrThrow().toString();
        var saved = ChatHistory.snapshotEntry(new GuiMessage(1, shown, null, GuiMessageSource.SYSTEM_SERVER, null), 1, json);
        assertEquals(line, saved.plain());
        var back = ChatHistory.restoreMessage(saved, 2, JsonOps.INSTANCE).content();
        assertEquals("From [MVP+] Name ♲: hi", back.getString());
        assertEquals(line, ChatFilterHook.beforeLayout(back, back.getString()));
        ChatHistory.prune(List.of(new GuiMessage(1, shown, null, GuiMessageSource.SYSTEM_SERVER, null)));
    }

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
