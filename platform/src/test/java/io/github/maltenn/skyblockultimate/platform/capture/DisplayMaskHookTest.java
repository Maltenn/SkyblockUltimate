package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import java.util.List;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.Test;

class DisplayMaskHookTest {
    @Test void copiesAndScope() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, () -> true);
        masks.onRefresh(() -> {});
        var row = Component.literal("§712/14/26 §8m11").append("§v").append("§85BD");
        assertSame(row, DisplayMaskHook.apply(Surface.SIDEBAR, row));
        masks.add(Id.of("test"), (surface, line) -> List.of(surface == Surface.CHAT
                ? new Mask(7, 16, "•• •• -••") : new Mask(9, 15, "m123AB")));
        var copy = DisplayMaskHook.apply(Surface.SIDEBAR, row);
        assertEquals("12/14/26 m123AB", copy.getString());
        assertEquals(0xAAAAAA, copy.getSiblings().getFirst().getStyle().getColor().getValue());
        for (var part : copy.getSiblings().subList(1, copy.getSiblings().size()))
            assertEquals(0x555555, part.getStyle().getColor().getValue());
        assertSame(row, DisplayMaskHook.rebuild(Surface.SIDEBAR, row, "12/14/26 m000AA"));
        var name = Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/profile"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("player")));
        var chat = Component.empty().append(Component.literal("Alice").setStyle(name)).append(": 12 70 -30");
        var result = DisplayMaskHook.apply(Surface.CHAT, chat);
        assertEquals("Alice: •• •• -••", result.getString());
        assertEquals(name, result.getSiblings().getFirst().getStyle());
        assertThrows(IllegalStateException.class, () -> DisplayMaskHook.drawSidebar(() -> {
            assertTrue(DisplayMaskHook.sidebar());
            throw new IllegalStateException();
        }));
        assertFalse(DisplayMaskHook.sidebar());
    }
}
