package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class CommandSendTest {
    @Test
    void aScreenIsToldWhatWouldBeLeftBehind() {
        List<String> hud = new ArrayList<>();
        List<String> screen = new ArrayList<>();
        List<String> sent = new ArrayList<>();
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var settings = new SettingsStore(thread);
        settings.set(KeyBook.MIN_GAP, 0L);
        var send = new CommandSend(settings, () -> true, () -> Optional.of("Yeti"), hud::add, LoggerFactory.getLogger("test"));
        send.sink = sent::add;
        send.playing = () -> true;

        assertFalse(send.send("warp hub", "Warp screen", screen::add));
        assertEquals(List.of("Yeti cocooned · press again to warp"), screen);
        assertEquals(List.of(), hud, "the line would stand behind the screen");
        assertEquals(List.of(), sent);
        assertTrue(send.send("warp hub", "Warp screen", screen::add));
        assertEquals(List.of("warp hub"), sent);

        assertFalse(send.send("warp park", "Command key 1", ""));
        assertEquals(List.of("Yeti cocooned · press again to warp"), hud, "a key still says it on the HUD");
    }
}
