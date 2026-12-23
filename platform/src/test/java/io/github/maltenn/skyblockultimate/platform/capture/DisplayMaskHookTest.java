package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import io.github.maltenn.skyblockultimate.core.text.ChatDisplayRegistry;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import java.util.Optional;
import java.util.List;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.Test;

class DisplayMaskHookTest {
    @Test void spoilerRevealsOnlyMaskedTextAndLeavesHistoryIntact() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        var display = new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, display, () -> true);
        masks.onRefresh(() -> {});
        display.onRefresh(() -> {});
        var content = Component.literal("||**Alice**||");
        var message = new GuiMessage(10, content, null, GuiMessageSource.SYSTEM_SERVER, null);
        ChatHistory.arriving(message);
        masks.add(Id.of("mask"), (surface, line) -> List.of(new Mask(4, 9, "Other")));
        display.add(Id.of("style"), line -> Decision.inline(List.of(
                new Inline(2, 11, 2, Effect.BOLD), new Inline(0, 13, 2, Effect.SPOILER))));
        var shown = DisplayMaskHook.display(message).content();
        assertEquals("█████", shown.getString());
        assertEquals(new HoverEvent.ShowText(Component.literal("Other")),
                shown.getSiblings().getFirst().getStyle().getHoverEvent());
        assertEquals("||**Alice**||", message.content().getString());
    }

    @Test void originalOffsetsAndEventsSurviveMaskAndDisplay() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        var display = new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, display, () -> true);
        masks.onRefresh(() -> {});
        display.onRefresh(() -> {});
        var name = Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/profile"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("player")));
        var content = Component.literal("§9Party §8> ").append(Component.literal("Alice: hi").setStyle(name));
        var message = new GuiMessage(10, content, null, GuiMessageSource.SYSTEM_SERVER, null);
        ChatHistory.arriving(message);
        long stamp = ChatHistory.stamp(message);
        assertSame(message, DisplayMaskHook.display(message));
        masks.add(Id.of("mask"), (surface, line) -> List.of(new Mask(8, 13, "Other")));
        display.add(Id.of("draw"), line -> {
            assertEquals("Party > Alice: hi", line.text());
            assertEquals(stamp, line.shownAtMillis());
            return new Decision(false, Optional.empty(), List.of(), Optional.empty(),
                    List.of(new Insert(0, List.of(new Span("☻ ", 0x5555FF, false)), Optional.of("Party"))),
                    List.of(Range.keep(8, line.text().length())));
        });
        for (int i = 0; i < 2; i++) {
            ChatHistory.arriving(message);
            var result = DisplayMaskHook.display(message).content();
            assertEquals("☻ Other: hi", result.getString());
            assertEquals(name, result.getSiblings().getLast().getStyle());
            assertEquals(new HoverEvent.ShowText(Component.literal("Party")),
                    result.getSiblings().getFirst().getStyle().getHoverEvent());
            assertSame(content, message.content());
        }
    }

    @Test void oneLocalTimeAfterASeparatorAndBeforeTheIcon() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        var display = new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, display, () -> true);
        display.onRefresh(() -> {});
        display.add(Id.of("time"), line -> Decision.insert(List.of(
                new Insert(line.start(), List.of(new Span("14:05 ", 0x808080, false)), Optional.empty()))));
        display.add(Id.of("icon"), line -> line.text().startsWith("Party > ", line.start())
                ? new Decision(false, Optional.empty(), List.of(), Optional.empty(),
                        List.of(new Insert(line.start(), List.of(new Span("☻ ", 0x5555FF, false)), Optional.of("Party"))),
                        List.of(Range.keep(0, line.start()), Range.keep(line.start() + 8, line.text().length())))
                : Decision.KEEP);
        for (String text : List.of("--------\nParty > Name: hi\nsecond", "[SBU] done", "--------")) {
            var message = new GuiMessage(0, Component.literal(text), null, GuiMessageSource.SYSTEM_CLIENT, null);
            assertSame(message, DisplayMaskHook.display(message)); // No arrival hook, no decoration.
            ChatHistory.arriving(message);
            String expected = text.contains("Party") ? "--------\n14:05 ☻ Name: hi\nsecond"
                    : text.startsWith("[") ? "14:05 [SBU] done" : text;
            assertEquals(expected, DisplayMaskHook.display(message).content().getString());
        }
    }

    @Test void firstRealRow() {
        assertEquals(-1, DisplayMaskHook.firstRow("  \n--------\n  "));
        assertEquals(10, DisplayMaskHook.firstRow("\n--------\n    centre\nbody"));
        assertEquals(9, DisplayMaskHook.firstRow("--------\n[SBU] message"));
    }

    @Test void copiesAndScope() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error)), () -> true);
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
