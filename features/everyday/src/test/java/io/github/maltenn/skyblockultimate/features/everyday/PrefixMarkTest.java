package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatDisplay.Line;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class PrefixMarkTest {
    @Test
    void allModesAndSwitches() {
        var names = List.of("Party", "Guild", "Officer", "Co-op", "Friend", "NPC");
        var glyphs = List.of("☻", "⚑", "★", "⌂", "♥", "»");
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            String text = (i == 5 ? "[NPC] " : name + " > ") + "Name: hi";
            for (var mode : List.of("full", "short", "hidden", "icon")) {
                var mark = new PrefixMark(mode, true, true, true, true, true);
                var disabled = new PrefixMark(mode, i != 0, i != 1 && i != 2, i != 3, i != 4, i != 5);
                assertSame(Decision.KEEP, disabled.decorate(text, 0, null));
                var decision = mark.decorate(text, 0, null);
                String kept = ChatLayoutPlanTest.shown(text, decision.layout());
                if (mode.equals("icon")) {
                    var insert = decision.inserts().getFirst();
                    assertEquals(glyphs.get(i) + " ", insert.spans().getFirst().text());
                    assertEquals(name, insert.hover().orElseThrow());
                    assertEquals("Name: hi", kept);
                } else if (i >= 4 || mode.equals("full")) assertSame(Decision.KEEP, decision);
                else assertEquals((mode.equals("short") ? name.charAt(0) + " > " : "") + "Name: hi", kept);
            }
        }
        String bridge = "Guild > Discord [name]: text";
        var icons = new PrefixMark("icon", true, true, true, true, true);
        assertEquals("Discord [name]: text", ChatLayoutPlanTest.shown(bridge, icons.decorate(bridge, 0, null).layout()));
        assertFalse(new PrefixMark("short", true, true, true, true, true).changes("Guild > Name left.", 0));
    }

    @Test
    void localTimesAfterASeparator() {
        var clock = Clock.fixed(Instant.parse("2026-12-22T19:05:09Z"), ZoneId.of("America/New_York"));
        var line = new Line("--------\nParty > Name: hi", 9, clock.millis());
        var expected = List.of("14:05 ", "14:05:09 ", "2:05 PM ", "2:05:09 PM ");
        int i = 0;
        for (var mode : List.of("24h", "24h_seconds", "12h", "12h_seconds")) {
            var time = new ChatTime(mode, clock.getZone());
            var insert = time.mark(line);
            assertEquals(9, insert.at());
            assertEquals(expected.get(i++), insert.spans().getFirst().text());
            assertEquals(mode.startsWith("12h") ? "22 Dec 2026, 2:05:09 PM" : "22 Dec 2026, 14:05:09", insert.hover().orElseThrow());
            assertNull(time.mark(new Line("    centred", 0, clock.millis())));
        }
        var time = new ChatTime("12h", clock.getZone());
        for (var hour : List.of(0, 12)) {
            var at = clock.instant().atZone(clock.getZone()).withHour(hour).toInstant().toEpochMilli();
            assertEquals(hour == 0 ? "12:05 AM " : "12:05 PM ",
                    time.mark(new Line("x", 0, at)).spans().getFirst().text());
        }
    }
}
