package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatSearch;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.slf4j.LoggerFactory;

/**
 * Search in the open chat: Ctrl+F turns the input line into a search field and only the lines found
 * stay, folded and restored ones included, with the words found in colour. The tab row, or Tab, picks
 * whose chat to search. A click on a line, or Enter for the lowest one in view, goes back to the whole
 * chat at that line and marks it; Escape goes back to where it was. What was typed before returns.
 * Nothing typed here is ever sent. Client thread only.
 */
public final class ChatSearchBar {
    private static final ChatChannel[] CHANNELS = {null, ChatChannel.PUBLIC, ChatChannel.PARTY, ChatChannel.GUILD,
            ChatChannel.PRIVATE, ChatChannel.NPC, ChatChannel.SYSTEM};
    /** Whose lines a search can keep, by the names on the tab row. */
    public static final List<String> CHATS = List.of("All", "Public", "Party", "Guild", "Private", "NPC", "System");
    private static final long MARK_NANOS = 4_000_000_000L, FADE_NANOS = 1_000_000_000L;
    private static final int NO_KEY = InputConstants.UNKNOWN.getValue();

    private static ChatSearch search;
    /** Index in {@link #CHATS}. */
    private static int chat;
    private static EditBox input;
    private static String draft = "";
    /** Why the last line asked for cannot be shown, until the search changes. */
    private static String note = "";
    /** Words from {@code /sbu chat find}, for the next chat screen. */
    private static String start;
    /** The key that began or ended a search: while it stays down, its repeats mean nothing. */
    private static int spent = NO_KEY;
    private static GuiMessage marked;
    private static long markedAt;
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
        chat = 0;
        note = "";
        marked = null;
    }

    /** Whether the key belongs to the search. */
    public static boolean key(EditBox field, KeyEvent event) {
        // The game repeats a key that stays down: Ctrl+F would flicker, and Enter would send the draft just put back.
        if (!event.repeat()) spent = NO_KEY;
        else if (event.key() == spent) return true;
        boolean find = event.key() == InputConstants.KEY_F && event.hasControlDown() && !event.hasAltDown();
        if (search == null) {
            if (!find || event.repeat()) return false;
            begin(field);
            if (search != null) spent = event.key();
            return search != null;
        }
        if (find || event.isEscape() || event.isConfirmation()) {
            if (event.repeat()) return true;
            spent = event.key();
            end(event.isConfirmation() && active() ? lowest() : null);
            return true;
        }
        if (event.isCycleFocus()) {
            if (!event.repeat()) choose(Math.floorMod(chat + (event.hasShiftDown() ? -1 : 1), CHATS.size()));
            return true;
        }
        // The chat's own use of these keys is the sent messages. Here they pick the line for Enter.
        if (event.isUp() || event.isDown()) {
            Minecraft.getInstance().gui.hud.getChat().scrollChat(event.isUp() ? 1 : -1);
            return true;
        }
        return false;
    }

    /** The input changed; {@code true} when it was the search, so no command suggestions show. */
    public static boolean typed(String text) {
        if (search == null) return false;
        var now = ChatSearch.of(text);
        if (!now.equals(search)) {
            search = now;
            changed();
        }
        return true;
    }

    /** Keeps the lines of one of {@link #CHATS}. */
    public static void choose(int index) {
        if (search == null || index == chat) return;
        chat = index;
        changed();
    }

    public static int chosen() {
        return chat;
    }

    private static void changed() {
        note = "";
        relayout();
    }

    public static boolean searching() {
        return search != null;
    }

    /** The screen closes in any way: the field gets its draft back before the game keeps it. */
    public static void closed() {
        if (search != null) end(null);
        marked = null;
    }

    /** Whether the search decides on this line, over tabs and folds. */
    public static boolean active() {
        return search != null && (!search.empty() || chat != 0);
    }

    public static boolean finds(GuiMessage message) {
        try {
            return !ChatHistory.isDivider(message)
                    && (chat == 0 || ChatStyle.channel(message.content()) == CHANNELS[chat]) && finds(search, message);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    /** By what the player reads, so a name that streamer mode covers cannot be found out here. */
    static boolean finds(ChatSearch search, GuiMessage message) {
        String shown = GameTexts.plain(DisplayMaskHook.shown(message).content());
        Supplier<String> sender = () -> ChatStyle.sender(DisplayMaskHook.masked(message.content()));
        // A translated line is found by the game's own words too.
        return search.finds(shown, sender) || GlossaryHook.enabled()
                && search.finds(GameTexts.plain(DisplayMaskHook.masked(message.content())), sender);
    }

    /** The message as the search shows it: the words found stand out. */
    public static GuiMessage marked(GuiMessage message) {
        if (search == null || search.words().isEmpty()) return message;
        try {
            var hits = search.hits(GameTexts.plain(message.content()));
            return hits.isEmpty() ? message : new GuiMessage(message.addedTime(),
                    ChatFilterHook.mark(message.content(), hits, ChatStyle.hitColor()),
                    message.signature(), message.source(), message.tag());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return message;
        }
    }

    /** A click in the open chat: on a line found it goes there. */
    public static boolean click(double x, double y) {
        if (!active()) return false;
        var view = view();
        int row = ChatSheet.rowAt(x, y);
        if (view == null || row < 0 || row >= view.sbu$visibleLines()) return false;
        end(view.sbu$lines().get(scroll(view) + row).parent());
        return true;
    }

    /** Ends the search, at this message when there is one. A line no tab shows leaves the search open. */
    private static void end(GuiMessage at) {
        if (at != null && !ChatStyle.reveal(at)) {
            note = "Folded away in the chat";
            return;
        }
        search = null;
        chat = 0;
        note = "";
        if (input != null) input.setValue(draft);
        input = null;
        draft = "";
        relayout();
        var view = view();
        if (at == null || view == null) return;
        view.sbu$show(at);
        marked = at;
        markedAt = System.nanoTime();
    }

    /** The message the search went to, for a few seconds. */
    public static GuiMessage markedMessage() {
        if (marked != null && System.nanoTime() - markedAt > MARK_NANOS) marked = null;
        return marked;
    }

    /** 1, falling to 0 in the last second. */
    public static float markStrength() {
        return Math.clamp((MARK_NANOS - (System.nanoTime() - markedAt)) / (float) FADE_NANOS, 0, 1);
    }

    private static ChatStyle.View view() {
        return Minecraft.getInstance().gui.hud.getChat() instanceof ChatStyle.View view ? view : null;
    }

    /** The lowest laid-out line in sight. */
    public static int scroll(ChatStyle.View view) {
        return view instanceof ChatPeekHook.ChatApplied peek ? peek.sbu$peekScroll() : 0;
    }

    /** The lowest line in view: the newest one found, or the one scrolled to. */
    private static GuiMessage lowest() {
        var view = view();
        if (view == null || view.sbu$lines().isEmpty()) return null;
        return view.sbu$lines().get(Math.clamp(scroll(view), 0, view.sbu$lines().size() - 1)).parent();
    }

    private static void relayout() {
        try {
            var view = view();
            if (view != null) {
                Minecraft.getInstance().gui.hud.getChat().resetChatScroll();
                view.sbu$refresh();
            }
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static void fail(Throwable e) {
        if (failed) return;
        failed = true;
        search = null;
        // Else the search would stand there as a message to send.
        if (input != null) input.setValue(draft);
        input = null;
        LoggerFactory.getLogger("skyblockultimate").warn("Chat search unavailable this session", e);
    }

    /** At the right end of the input line: what this field is now, and how many lines were found. */
    public static void draw(GuiGraphicsExtractor graphics) {
        if (search == null) return;
        var view = view();
        String text = !note.isEmpty() ? note : !active() || view == null ? "Words or from:name · Tab picks a chat"
                : found(view.sbu$lines()) + " found · Enter or click shows it in place";
        if (chat != 0 && !ChatSheet.tabsShown()) text = CHATS.get(chat) + " · " + text;
        var font = Minecraft.getInstance().font;
        graphics.text(font, text, graphics.guiWidth() - 6 - font.width(text), graphics.guiHeight() - 12, 0xFF9C9FD0, false);
    }

    /** Messages, not wrapped lines. */
    static int found(List<GuiMessage.Line> lines) {
        int count = 0;
        GuiMessage last = null;
        for (var line : lines) {
            if (line.parent() != last) count++;
            last = line.parent();
        }
        return count;
    }
}
