package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.platform.chat.CopyText.Variant;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

class ChatCopyTest {
    @Test
    void usesGameTextFormattingAndHoverCapture() {
        var content = Component.literal("Invite").withStyle(ChatFormatting.GREEN).withStyle(style ->
                style.withHoverEvent(new HoverEvent.ShowText(Component.literal("§eClick to join"))));
        var line = FormattedCharSequence.forward("vite", Style.EMPTY);
        assertEquals("§aInvite", ChatCopy.build(Variant.FORMATTED, content, line));
        assertEquals("Invite\n\nClick to join", ChatCopy.build(Variant.WITH_HOVER, content, line));
        assertEquals("vite", ChatCopy.build(Variant.LINE, content, line));
    }

    @Test
    void confirmationIsLocalAndQuietByDefault() {
        List<String> calls = new ArrayList<>();
        Alerts output = new Alerts() {
            public void title(String text, double seconds) { throw new AssertionError(); }
            public void chat(String text) { throw new AssertionError(); }
            public void chat(String text, String hover) { calls.add(text + " " + hover); }
            public void sound(Sound sound) { calls.add(sound.name()); }
        };
        ChatCopy.confirm(output, "off", Variant.MESSAGE, "ignored");
        assertEquals(List.of(), calls);
        ChatCopy.confirm(output, "hint", Variant.LINE, "line");
        assertEquals(List.of("PING"), calls);
        ChatCopy.confirm(output, "chat", Variant.WITH_HOVER, "x".repeat(210));
        assertEquals(List.of("PING", "PING", "Copied with hover " + "x".repeat(200)), calls);
    }
}
