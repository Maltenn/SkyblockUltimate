package io.github.maltenn.skyblockultimate.core.presence;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PipeTransportTest {
    @Test void candidates() {
        var windows = PipeTransport.candidates("Windows 11", Map.of());
        assertEquals(10, windows.size());
        for (int i = 0; i < 10; i++) assertEquals("\\\\.\\pipe\\discord-ipc-" + i, windows.get(i));
        var env = new HashMap<String, String>();
        env.put("XDG_RUNTIME_DIR", "/run/user/1000");
        env.put("TMPDIR", "/tmp");
        env.put("TMP", null);
        var unix = PipeTransport.candidates("Linux", env);
        assertEquals(100, unix.size());
        assertEquals(100, new HashSet<>(unix).size());
        assertEquals("/run/user/1000/discord-ipc-0", unix.getFirst());
        assertEquals("/tmp/.flatpak/com.discordapp.Discord/xdg-run/discord-ipc-9", unix.getLast());
        assertEquals(unix, PipeTransport.candidates("Mac OS X", env));
    }
}
