package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

class ChatScrollTest {
    private static GuiMessage message(String text) {
        return new GuiMessage(0, Component.literal(text), null, null, null);
    }

    /** Two lines for each message, the newest first. */
    private static List<GuiMessage.Line> lines(GuiMessage... newestFirst) {
        var lines = new ArrayList<GuiMessage.Line>();
        for (var one : newestFirst) {
            lines.add(new GuiMessage.Line(one, FormattedCharSequence.EMPTY, true));
            lines.add(new GuiMessage.Line(one, FormattedCharSequence.EMPTY, false));
        }
        return lines;
    }

    @Test
    void theViewStaysOnItsLine() {
        var a = message("a");
        var b = message("b");
        var c = message("c");
        var d = message("d");
        var before = lines(a, b, c, d);
        assertEquals(0, ChatScroll.restore(before, 0, lines(b, c, d)), "the newest line stays in view");
        assertEquals(5, ChatScroll.restore(before, 5, before));
        assertEquals(3, ChatScroll.restore(before, 5, lines(a, c, d)), "a block below it went");
        assertEquals(5, ChatScroll.restore(before, 5, lines(a, b, c)), "one above it went");
        assertEquals(4, ChatScroll.restore(before, 5, lines(a, b, d)), "its own went: on to the older one");
        assertEquals(2, ChatScroll.restore(before, 7, lines(a)), "nothing left there");
    }
}
