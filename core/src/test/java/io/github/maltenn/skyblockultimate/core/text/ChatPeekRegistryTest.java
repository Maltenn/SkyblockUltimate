package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatPeek.Config;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class ChatPeekRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final ChatPeekRegistry peek = new ChatPeekRegistry(thread);

    ChatPeekRegistryTest() {
        thread.bindToCurrentThread();
    }

    @Test
    void holdAndToggleRequireFreshInputAfterScreens() {
        peek.report(true);
        for (String mode : new String[]{"hold", "toggle"}) {
            var handle = peek.apply(new Config(mode, true));
            peek.input(false, true, false);
            assertFalse(peek.open());
            peek.input(true, true, false);
            peek.input(false, true, false);
            assertTrue(peek.open());
            peek.input(false, false, false);
            assertEquals(mode.equals("toggle"), peek.open());
            if (peek.open()) {
                peek.input(true, false, false);
                assertFalse(peek.open());
            }
            peek.input(true, true, false);
            assertTrue(peek.open());
            peek.input(true, true, true);
            assertFalse(peek.open());
            peek.input(false, true, false);
            assertFalse(peek.open());
            peek.input(true, true, false);
            assertTrue(peek.open());
            handle.close();
            assertFalse(peek.open());
            peek.input(true, true, false);
            assertFalse(peek.open());
        }
    }

    @Test
    void latestLiveOwnerAndAvailability() {
        var hold = new Config("hold", false);
        var toggle = new Config("toggle", true);
        var first = peek.apply(hold);
        peek.apply(toggle);
        assertEquals(toggle, peek.config());
        first.set(hold);
        assertEquals(hold, peek.config());
        first.close();
        first.set(hold);
        assertEquals(toggle, peek.config());
        peek.input(true, true, false);
        assertFalse(peek.open());
        peek.report(true);
        peek.input(true, false, false);
        assertTrue(peek.open());
        peek.report(false);
        assertFalse(peek.open());
    }

    @Test
    void rejectsInvalidModeAndForeignThread() {
        assertThrows(IllegalArgumentException.class, () -> new Config("smart", true));
        CompletableFuture.runAsync(() -> assertThrows(IllegalStateException.class,
                () -> peek.input(true, true, false))).join();
    }
}
