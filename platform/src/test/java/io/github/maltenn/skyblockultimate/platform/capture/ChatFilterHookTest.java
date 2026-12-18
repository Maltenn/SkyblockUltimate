package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

class ChatFilterHookTest {
    @Test
    void preservesBothHalvesAndIsolatesTheIcon() {
        var name = Style.EMPTY.withColor(123).withClickEvent(new ClickEvent.RunCommand("/profile"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("player")));
        var rank = Style.EMPTY.withColor(456);
        var message = Component.literal("[VIP] ").setStyle(rank)
                .append(Component.literal("Name: hi").setStyle(name));
        var decision = Decision.insert(List.of(new Insert(10, List.of(new Span(" ♲", 0xAAAAAA, false)),
                Optional.of("Ironman"))));
        var result = ChatFilterHook.decorate(message, message.getString(), decision);
        assertEquals("[VIP] Name ♲: hi", result.getString());
        var parts = result.getSiblings();
        assertEquals(rank, parts.get(0).getStyle());
        for (int i : List.of(1, 3)) {
            assertEquals(name, parts.get(i).getStyle());
            assertEquals(name.getClickEvent(), parts.get(i).getStyle().getClickEvent());
        }
        var icon = parts.get(2).getStyle();
        assertEquals(0xAAAAAA, icon.getColor().getValue());
        assertEquals(new HoverEvent.ShowText(Component.literal("Ironman")), icon.getHoverEvent());
        assertNull(icon.getClickEvent());
        assertSame(message, ChatFilterHook.decorate(message, "wrong", decision));
        var legacy = Component.literal("§a[VIP] Name: hi");
        assertSame(legacy, ChatFilterHook.decorate(legacy, message.getString(), decision));
    }
}
