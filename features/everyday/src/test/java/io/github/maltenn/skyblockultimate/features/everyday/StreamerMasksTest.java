package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.everyday.StreamerPatterns.*;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.*;

class StreamerMasksTest {
    private final StreamerIds ids = new StreamerIds(4);
    private final StreamerMasks masks = new StreamerMasks(ids, new StreamerMasks.Style("hide", true, true));

    @Test void offsets() {
        assertEquals(List.of(new Mask(9, 17, "m••🎂•••")),
                masks.masks(Surface.SIDEBAR, "12/14/26 m11🎂5BD"));
        for (var key : List.of(SIDEBAR, CLOSING, TAB, SENDING, REQUEST, TOKEN)) {
            Surface surface = key == SIDEBAR || key == CLOSING ? Surface.SIDEBAR
                    : key == TAB ? Surface.TAB_LIST : key == TOKEN ? Surface.COMMAND_OUTPUT : Surface.CHAT;
            for (String line : key.examples()) {
                var m = key.compiled().matcher(line);
                assertTrue(m.matches());
                var actual = masks.masks(surface, "  " + line + " ");
                if (m.group("server") == null) assertTrue(actual.isEmpty());
                else assertEquals(List.of(new Mask(2 + m.start("server"), 2 + m.end("server"),
                        ids.dots(m.group("server")))), actual);
            }
        }
        for (var surface : Surface.values())
            for (String line : StreamerPatternsTest.NEGATIVE) assertTrue(masks.masks(surface, line).isEmpty(), line);
    }

    @Test void shares() {
        for (var key : List.of(CHANNEL, PRIVATE, PUBLIC)) {
            for (String line : key.examples()) {
                var coords = COORDS.compiled().matcher(line);
                var actual = masks.masks(Surface.CHAT, line);
                if (!coords.find()) {
                    assertTrue(actual.isEmpty(), line);
                    continue;
                }
                assertEquals(3, actual.size(), line);
                int i = 0;
                for (String axis : List.of("x", "y", "z"))
                    assertEquals(new Mask(coords.start(axis), coords.end(axis),
                            coords.group(axis).replaceAll("[0-9]", "•")), actual.get(i++));
            }
        }
        for (String sender : List.of("Party > Alice ♲", "P> Alice", "Alice", "[287] ♲ [MVP+] Alice", "Alice 287")) {
            assertEquals(4, masks.masks(Surface.CHAT, sender + ": join mini70CE 12 70 -30").size(), sender);
        }
        assertEquals(1, masks.masks(Surface.CHAT, "Sending to server mini70CE...  ×2").size());
        for (String request : List.of("Request join for Hub mini70CE...", "Request join for Hub #12 (mini70CE)...")) {
            assertEquals(1, masks.masks(Surface.CHAT, request).size(), request);
        }
        String line = "Party > Alice: join mini70CE 12 70 -30";
        assertEquals(4, masks.masks(Surface.CHAT, line).size());
        assertEquals(3, new StreamerMasks(ids, new StreamerMasks.Style("off", true, true)).masks(Surface.CHAT, line).size());
        assertEquals(1, new StreamerMasks(ids, new StreamerMasks.Style("hide", false, true)).masks(Surface.CHAT, line).size());
    }
}
