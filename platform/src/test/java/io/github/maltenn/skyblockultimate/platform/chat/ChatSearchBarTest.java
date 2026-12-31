package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Mask;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.text.ChatDisplayRegistry;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.core.text.GlossaryStore;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.chat.ChatSearch;
import io.github.maltenn.skyblockultimate.domain.chat.ChatSearch.Hit;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatSearchBarTest {
    private DisplayMaskRegistry masks;

    @BeforeEach void hooks() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        var display = new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, display, () -> true);
        masks.onRefresh(() -> {});
        display.onRefresh(() -> {});
        var catalog = new PatternCatalog();
        ChatPatterns.register(catalog);
        ChatStyle.setCatalog(catalog);
    }

    @AfterEach void leaveNothing() {
        ChatStyle.setCatalog(null);
    }

    private static boolean finds(String typed) {
        return ChatSearchBar.finds(ChatSearch.of(typed), new GuiMessage(0, Component.literal("§9Party §8> §b[MVP+] Alice§f: carry"),
                null, GuiMessageSource.SYSTEM_SERVER, null));
    }

    @Test void byWordsAndSender() {
        assertTrue(finds("carry alice"));
        assertTrue(finds("from:ali carry"));
        assertFalse(finds("from:party"));
        assertFalse(finds("carry f7"));
    }

    @Test void aTranslatedLineIsFoundInBothLanguages(@TempDir Path folder) {
        var words = new GlossaryStore(folder, Runnable::run, problem -> fail(problem));
        GlossaryHook.install(words, () -> false);
        words.language("de_de");
        var on = words.activate();
        try {
            var line = new GuiMessage(0, Component.literal("§cThere are blocks in the way!"), null, GuiMessageSource.SYSTEM_SERVER, null);
            assertTrue(ChatSearchBar.finds(ChatSearch.of("blöcke"), line));
            assertTrue(ChatSearchBar.finds(ChatSearch.of("blocks in"), line));
            assertFalse(ChatSearchBar.finds(ChatSearch.of("stone"), line));
        } finally {
            on.close();
        }
    }

    @Test void aCoveredNameIsNotFoundOut() {
        masks.add(Id.of("mask"), (surface, line) -> {
            int at = line.indexOf("Alice");
            return at < 0 ? List.of() : List.of(new Mask(at, at + 5, "Other"));
        });
        assertFalse(finds("alice"));
        assertFalse(finds("from:alice"));
        assertTrue(finds("from:other carry"), "by the name on the screen");
    }

    @Test void wordsStandOutAndKeepTheirClicks() {
        var name = Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/profile"));
        var line = Component.literal("§9Party ").append(Component.literal("Alice").setStyle(name)).append(": hi");
        var hits = ChatSearch.of("y_ali".replace('_', ' ')).hits("Party Alice: hi");
        assertEquals(List.of(new Hit(4, 5), new Hit(6, 9)), hits);
        var marked = ChatFilterHook.mark(line, hits, 0x123456);
        assertEquals("Party Alice: hi", marked.getString());
        var parts = marked.getSiblings();
        assertEquals(List.of("Part", "y", " ", "Ali", "ce", ": hi"), parts.stream().map(Component::getString).toList());
        assertEquals(name.withColor(0x123456).withUnderlined(true), parts.get(3).getStyle());
        assertEquals(name, parts.get(4).getStyle());
        assertFalse(parts.get(0).getStyle().isUnderlined());
        assertSame(line, ChatFilterHook.mark(line, List.of(), 0));
    }
}
