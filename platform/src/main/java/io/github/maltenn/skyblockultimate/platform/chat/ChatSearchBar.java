package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.domain.chat.ChatSearch;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/**
 * Search in the open chat: Ctrl+F turns the input line into a search field and only the lines found
 * stay, folded and restored ones included. Enter goes back to the whole chat at the line found,
 * Escape to where it was, and what was typed before returns. Nothing typed here is ever sent.
 * Client thread only.
 */
public final class ChatSearchBar {
    private static ChatSearch search;
    private static EditBox input;
    private static String draft = "";
    /** Words from {@code /sbu chat find}, for the next chat screen. */
    private static String start;
    private static boolean failed;

    private ChatSearchBar() {}

    /** The next chat screen starts with this search. */
    static void next(String words) {
        start = words;
    }

    /** The chat screen's input exists. */
    public static void opened(EditBox field) {
        if (search != null) {
            input = field; // the window changed size
            return;
        }
        if (start == null) return;
        String words = start;
        start = null;
        begin(field);
        if (search == null) return; // else the words would stand there as a message to send
        field.setValue(words);
        typed(words);
    }

    static boolean available() {
        return !failed;
    }

    private static void begin(EditBox field) {
        if (failed || !ChatHistory.searchOn()) return;
        input = field;
        draft = field.getValue();
        // Before the search starts, so that the game takes away its suggestions for the draft.
        field.setValue("");
        search = ChatSearch.of("");
    }

    /** Whether the key belongs to the search. */
    public static boolean key(EditBox field, KeyEvent event) {
        if (search == null) {
            if (event.key() != InputConstants.KEY_F || !event.hasControlDown() || event.hasAltDown()) return false;
            begin(field);
            return search != null;
        }
        if (event.isEscape() || event.key() == InputConstants.KEY_F && event.hasControlDown()) {
            end(null);
            return true;
        }
        if (event.isConfirmation()) {
            end(search.empty() ? null : newest());
            return true;
        }
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) return false;
        // The chat's own use of these keys: sent messages and command suggestions.
        return event.isUp() || event.isDown() || event.isCycleFocus();
    }

    /** The input changed; {@code true} when it was the search, so no command suggestions show. */
    public static boolean typed(String text) {
        if (search == null) return false;
        var now = ChatSearch.of(text);
        if (!now.equals(search)) {
            search = now;
            relayout();
        }
        return true;
    }

    public static boolean searching() {
        return search != null;
    }

    /** The screen closes in any way: the field gets its draft back before the game keeps it. */
    public static void closed() {
        if (search != null) end(null);
    }

    /** Whether the search decides on this line, over tabs and folds. */
    public static boolean active() {
        return search != null && !search.empty();
    }

    public static boolean finds(Component content) {
        return search.finds(content.getString());
    }

    private static void end(GuiMessage at) {
        search = null;
        if (input != null) input.setValue(draft);
        input = null;
        draft = "";
        relayout();
        if (at != null) jump(at);
    }

    private static ChatStyle.View view() {
        return Minecraft.getInstance().gui.hud.getChat() instanceof ChatStyle.View view ? view : null;
    }

    /** The lowest line in view: the newest one found, or the one scrolled to. */
    private static GuiMessage newest() {
        var view = view();
        if (view == null || view.sbu$lines().isEmpty()) return null;
        int scroll = view instanceof ChatPeekHook.ChatApplied peek ? peek.sbu$peekScroll() : 0;
        return view.sbu$lines().get(Math.clamp(scroll, 0, view.sbu$lines().size() - 1)).parent();
    }

    private static void jump(GuiMessage message) {
        var view = view();
        var lines = view.sbu$lines();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).parent() != message) continue;
            var chat = Minecraft.getInstance().gui.hud.getChat();
            chat.resetChatScroll();
            chat.scrollChat(Math.max(0, i - 2));
            return;
        }
    }

    private static void relayout() {
        try {
            var view = view();
            if (view != null) {
                Minecraft.getInstance().gui.hud.getChat().resetChatScroll();
                view.sbu$refresh();
            }
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            search = null;
            LoggerFactory.getLogger("skyblockultimate").warn("Chat search unavailable this session", e);
        }
    }

    /** At the right end of the input line: what this field is now, and how many lines were found. */
    public static void draw(GuiGraphicsExtractor graphics) {
        if (search == null) return;
        var view = view();
        String text = search.empty() || view == null ? "Search chat"
                : found(view.sbu$lines()) + " found · Enter shows it in place";
        var font = Minecraft.getInstance().font;
        graphics.text(font, text, graphics.guiWidth() - 6 - font.width(text), graphics.guiHeight() - 12, 0xFF9C9FD0, false);
    }

    /** Messages, not wrapped lines. */
    static int found(java.util.List<GuiMessage.Line> lines) {
        int count = 0;
        GuiMessage last = null;
        for (var line : lines) {
            if (line.parent() != last) count++;
            last = line.parent();
        }
        return count;
    }
}
