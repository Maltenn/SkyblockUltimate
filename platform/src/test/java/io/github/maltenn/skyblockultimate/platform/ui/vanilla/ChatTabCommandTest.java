package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle.Tab;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatTabCommandTest {
    @BeforeEach
    @AfterEach
    void newSession() {
        ChatStyle.reset();
    }

    @Test
    void allAndChatShareOneChannelSoItIsSentOnce() {
        assertEquals("chat a", ChatStyle.toSend(Tab.ALL));
        ChatStyle.commandSent("chat a");
        assertNull(ChatStyle.toSend(Tab.CHAT));
        assertEquals("chat g", ChatStyle.toSend(Tab.GUILD));
        ChatStyle.commandSent("chat g");
        assertNull(ChatStyle.toSend(Tab.SYSTEM));
        assertEquals("chat a", ChatStyle.toSend(Tab.CHAT));
    }

    @Test
    void aChannelThePlayerTypedIsLeftAgain() {
        ChatStyle.commandSent("chat a");
        ChatStyle.commandSent("chat p");
        assertEquals("chat a", ChatStyle.toSend(Tab.CHAT));
    }

    @Test
    void aNewConnectionStartsUnknown() {
        ChatStyle.commandSent("chat a");
        ChatStyle.sessionEnded();
        assertEquals("chat a", ChatStyle.toSend(Tab.CHAT));
    }
}
