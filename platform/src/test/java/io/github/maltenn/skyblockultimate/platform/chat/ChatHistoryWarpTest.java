package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryEntry;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryScope;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** An island change empties the chat and puts the same lines back before the next join. */
class ChatHistoryWarpTest {
    private static final ChatHistoryScope HYPIXEL = ChatHistoryScope.of(new UUID(0, 1), "mc.hypixel.net", false, false);
    private static final ChatHistoryScope OTHER = ChatHistoryScope.of(new UUID(0, 1), "example.org", false, false);
    private final GuiMessage newer = line(102);
    private final GuiMessage older = line(101);

    @AfterEach
    void forget() {
        ChatHistory.cleared(List.of());
        ChatHistory.joined(OTHER, List.of());
    }

    @Test
    void theEarlierChatIsNotAddedAgainOnEveryIslandChange() {
        ChatHistory.joined(HYPIXEL, List.of());
        ChatHistory.restored = true;
        for (int warp = 0; warp < 3; warp++) {
            ChatHistory.cleared(List.of(newer, older));
            ChatHistory.prune(List.of()); // ticks go on while the chat is empty
            ChatHistory.arriving(newer); // laid out again
            ChatHistory.joined(HYPIXEL, List.of(newer, older));
            assertTrue(ChatHistory.restored);
            assertEquals(102, ChatHistory.stamp(newer), "a line keeps the time it arrived");
            assertEquals(101, ChatHistory.stamp(older));
        }
    }

    @Test
    void aWarpWithNothingInTheChatRestoresNothingAgain() {
        ChatHistory.joined(HYPIXEL, List.of());
        ChatHistory.restored = true;
        ChatHistory.cleared(List.of());
        ChatHistory.joined(HYPIXEL, List.of());
        assertTrue(ChatHistory.restored);
    }

    @Test
    void aChatThatStartsAnewOrAnotherServerGetsItsEarlierChat() {
        ChatHistory.joined(HYPIXEL, List.of());
        ChatHistory.restored = true;
        ChatHistory.cleared(List.of(newer));
        ChatHistory.joined(HYPIXEL, List.of());
        assertFalse(ChatHistory.restored);
        ChatHistory.restored = true;
        ChatHistory.joined(OTHER, List.of(newer));
        assertFalse(ChatHistory.restored);
    }

    private static GuiMessage line(long at) {
        return ChatHistory.restoreMessage(new ChatHistoryEntry(at, "server", "", "", "hi"), 1, JsonOps.INSTANCE);
    }
}
