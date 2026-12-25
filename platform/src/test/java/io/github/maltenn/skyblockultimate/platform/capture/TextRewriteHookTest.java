package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Mask;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Rule;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.text.ChatDisplayRegistry;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.core.text.TextRewriteStore;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextRewriteHookTest {
    @TempDir Path folder;
    private TextRewriteStore store;
    private DisplayMaskRegistry masks;

    @BeforeEach void install() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        var display = new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, display, () -> true);
        masks.onRefresh(() -> {});
        store = new TextRewriteStore(folder, Runnable::run, e -> fail(e));
        store.account(UUID.randomUUID());
        TextRewriteHook.install(store);
        store.onRefresh(() -> {});
        store.activate();
    }

    @AfterEach void clear() { store.save(List.of()); }

    private void change(String find, String replacement) {
        store.save(List.of(new Rule(find, replacement, true, false, EnumSet.allOf(Place.class), true)));
    }

    private static GuiMessage message(Component text) {
        return new GuiMessage(1, text, null, GuiMessageSource.SYSTEM_SERVER, null);
    }

    @Test void crossesRunsRetainsEventsAndRestoresSuffix() {
        change("red apple", "Big &aPear");
        var style = Style.EMPTY.withColor(123).withClickEvent(new ClickEvent.SuggestCommand("/hello"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("hello")));
        var source = Component.literal("red ").setStyle(style).append(Component.literal("§capple!"));
        var stored = message(source);
        var visible = DisplayMaskHook.display(stored).content();
        assertEquals("Big Pear!", visible.getString());
        var first = visible.getSiblings().getFirst().getStyle();
        assertEquals(style.getColor(), first.getColor());
        assertEquals(style.getClickEvent(), first.getClickEvent());
        var second = visible.getSiblings().get(1).getStyle();
        assertEquals(style.getHoverEvent(), second.getHoverEvent());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), second.getColor());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), visible.getSiblings().getLast().getStyle().getColor());
        assertEquals("red apple!", GameTexts.plain(stored.content()));
    }

    @Test void ownNameTakesAFadeAndStylesAndKeepsItsClick() {
        change("Alice", "&#ff0000-#0000ff&lAl&r!");
        var click = new ClickEvent.SuggestCommand("/msg Alice");
        var visible = DisplayMaskHook.display(message(Component.literal("Alice")
                .setStyle(Style.EMPTY.withColor(123).withItalic(true).withClickEvent(click)))).content();
        assertEquals("Al!", visible.getString());
        var parts = visible.getSiblings().stream().map(Component::getStyle).toList();
        assertEquals(List.of(0xff0000, 0x0000ff, 123), parts.stream().map(s -> s.getColor().getValue()).toList());
        assertEquals(List.of(true, true, false), parts.stream().map(Style::isBold).toList());
        assertTrue(parts.stream().allMatch(s -> s.isItalic() && click.equals(s.getClickEvent())));
    }

    @Test void commandsAndLocalOutputAreProtected() {
        change("Alice", "Bob");
        var prompt = message(Component.literal("Alice ").append(Component.literal("accept")
                .withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/party accept Alice")))));
        assertSame(prompt, DisplayMaskHook.display(prompt));
        var local = message(Component.literal("[SBU] Alice"));
        assertSame(local, DisplayMaskHook.display(local));
    }

    @Test void masksWinAndRulesSeeAlias() {
        var source = message(Component.literal("Alice"));
        masks.add(Id.of("privacy"), (surface, line) -> List.of(new Mask(0, 5, "Other")));
        change("Alice", "Seen");
        assertEquals("Other", DisplayMaskHook.display(source).content().getString());
        change("Other", "Friend");
        assertEquals("Friend", DisplayMaskHook.display(source).content().getString());
        change("Other", "Alice");
        assertEquals("Other", DisplayMaskHook.display(source).content().getString());
    }

    @Test void sidebarAndTabUseSeparateDisplayCopies() {
        var original = Component.literal("Apple");
        var sidebar = io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface.SIDEBAR;
        var tab = io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface.TAB_LIST;
        store.save(List.of(new Rule("Apple", "A", true, false, EnumSet.of(Place.SIDEBAR), true),
                new Rule("Apple", "Banana", true, false, EnumSet.of(Place.TAB), true)));
        assertEquals("A", DisplayMaskHook.apply(sidebar, original).getString());
        assertEquals("Banana", DisplayMaskHook.apply(tab, original).getString());
        assertEquals("Apple", GameTexts.of(original).plain());
        store.save(List.of());
        assertSame(original, DisplayMaskHook.apply(sidebar, original));
        assertSame(original, DisplayMaskHook.apply(tab, original));
    }

    @Test void serverTitleAndModRowsStayTruthful() {
        change("Sword", "Stick");
        List<Component> rows = new ArrayList<>(List.of(Component.literal("Sword"), Component.literal("Sword lore")));
        var before = List.copyOf(rows);
        rows.add(Component.literal("Sword price"));
        TextRewriteHook.tooltip(rows, before, true);
        assertEquals(List.of("Sword", "Stick lore", "Sword price"), rows.stream().map(Component::getString).toList());
        TextRewriteHook.tooltip(rows, before, false);
        assertEquals("Stick", rows.getFirst().getString());
        assertEquals("Sword", before.getFirst().getString());
    }
}
