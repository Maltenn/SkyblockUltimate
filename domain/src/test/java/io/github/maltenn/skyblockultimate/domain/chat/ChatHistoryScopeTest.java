package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChatHistoryScopeTest {
    @Test void keys() {
        var account = java.util.UUID.randomUUID();
        var main = ChatHistoryScope.of(account, "mc.hypixel.net", false, false);
        for (String alias : List.of("MC.Hypixel.NET:25565", "stuck.hypixel.net")) {
            assertEquals(main, ChatHistoryScope.of(account, alias, false, false));
        }
        assertNotEquals(main, ChatHistoryScope.of(java.util.UUID.randomUUID(), "hypixel.net", false, false));
        assertEquals("singleplayer", ChatHistoryScope.of(account, null, true, false).host());
        assertEquals("realms", ChatHistoryScope.of(account, null, false, true).host());
        for (String address : List.of("../x", "[2001:db8::1]:25565", "nothypixel.net")) {
            var other = ChatHistoryScope.of(account, address, false, false);
            assertNotEquals(main, other);
            assertTrue(other.fileName().matches("[a-z0-9._-]+"));
            assertFalse(other.fileName().contains(".."));
        }
    }
}
