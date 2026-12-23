package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HoverCompactTest {
    @Test void preserveHoverOnceAndRefuseUnsafeRowsAtomically() {
        var calls = new AtomicInteger();
        var lines = Collections.nCopies(10, "reward");
        var fold = Decision.compact(lines, "gift", calls::incrementAndGet);
        var rows = new ArrayList<GuiMessage>();
        for (String line : lines) rows.add(new GuiMessage(0, Component.literal(line), null, null, null));
        var text = Component.literal("re").append("ward").withStyle(s ->
                s.withHoverEvent(new HoverEvent.ShowText(Component.literal("loot"))));
        rows.set(1, new GuiMessage(0, text, new MessageSignature(new byte[256]), null, null));
        assertFalse(ChatFilterHook.compact(rows, fold));
        rows.set(1, new GuiMessage(0, text.copy().withStyle(s ->
                s.withClickEvent(new ClickEvent.RunCommand("/test"))), null, null, null));
        assertFalse(ChatFilterHook.compact(rows, fold));
        rows.set(1, new GuiMessage(0, text, null, null, null));
        assertFalse(ChatFilterHook.compact(rows, Decision.compact(lines.subList(0, 2), "contest")));
        assertEquals(10, rows.size());
        assertEquals(0, calls.get());
        assertTrue(ChatFilterHook.compact(rows, fold));
        assertEquals(1, calls.get());
        assertEquals(1, rows.size());
        var hover = (HoverEvent.ShowText) rows.getFirst().content().getStyle().getHoverEvent();
        assertEquals("reward\n".repeat(9) + "loot\nreward", hover.value().getString());
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(
                Collections.nCopies(Decision.MAX_HOVER_LINES + 1, "x"), "gift", () -> {}));
    }
}
