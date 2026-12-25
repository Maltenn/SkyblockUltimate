package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.chat.ChatLine;
import io.github.maltenn.skyblockultimate.core.chat.ChatLine.Hidden;
import io.github.maltenn.skyblockultimate.core.chat.ChatSearchPage;
import io.github.maltenn.skyblockultimate.core.text.HiddenLines;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * The chat search ({@code /sbu chat search}, Ctrl+F or the glass in the open chat). A thin bridge: the page
 * lives in {@code core.chat} and is tested there.
 */
public final class ChatSearchScreen extends PageScreen<ChatSearchPage> {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ENGLISH);

    /**
     * @param typed what stood in the chat box, which is there again after a jump
     * @param settings opens the settings of the feature that hid a line
     * @param back the screen to return to, or null for the game
     */
    public ChatSearchScreen(HudHost host, HiddenLines hidden, String query, String typed, Consumer<Id> settings,
            Supplier<Screen> back) {
        super("Chat search", host, new ChatSearchPage(line -> jump((GuiMessage) line.source(), typed)), back);
        page().setLines(chat(), hidden(hidden, settings));
        if (!query.isBlank()) page().search().setText(query.strip());
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().search();
    }

    private static List<GuiMessage> messages() {
        return Minecraft.getInstance().gui.hud.getChat() instanceof ChatStyle.View view ? view.sbu$messages() : List.of();
    }

    private static List<ChatLine> chat() {
        var lines = new ArrayList<ChatLine>();
        for (GuiMessage message : messages()) {
            if (ChatHistory.isDivider(message)) continue;
            add(lines, message, message.content(), ChatHistory.stamp(message), null);
        }
        return lines;
    }

    private static List<ChatLine> hidden(HiddenLines hidden, Consumer<Id> settings) {
        var lines = new ArrayList<ChatLine>();
        for (var entry : hidden.entries()) {
            String owner = entry.owner().value();
            String by = Language.getInstance().getOrDefault("skyblockultimate.feature." + owner,
                    owner.equals("core.custom") ? "Your rule" : owner);
            add(lines, null, Component.literal(entry.text()), entry.atMillis(), new Hidden(by,
                    entry.kind().map(kind -> kind.name()).orElse(""), entry.kind().map(kind -> kind.showAgain()).orElse(null),
                    () -> settings.accept(entry.owner())));
        }
        return lines;
    }

    private static void add(List<ChatLine> lines, GuiMessage source, Component content, long at, Hidden hidden) {
        // As streamer mode shows it: the search must not give away what the chat covers.
        String text = DisplayMaskHook.masked(content);
        if (text.isBlank()) return;
        lines.add(new ChatLine(source, at < 0 ? "" : when(at), text, ChatStyle.channel(content), ChatStyle.sender(content), hidden));
    }

    private static String when(long millis) {
        var at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
        return (at.toLocalDate().equals(LocalDate.now()) ? TIME : DAY).format(at);
    }

    /** Opens the chat at this message and marks it. Says why not when that fails. */
    private static String jump(GuiMessage message, String typed) {
        Minecraft client = Minecraft.getInstance();
        if (!(client.gui.hud.getChat() instanceof ChatStyle.View view)
                || view.sbu$messages().stream().noneMatch(m -> m == message)) return "No longer in chat";
        if (!ChatStyle.reveal(message)) return "Folded away by the calm chat";
        client.gui.setScreen(new ChatScreen(typed, false));
        // Only now is the chat as tall as it is when open.
        view.sbu$show(message);
        ChatSheet.mark(message);
        return "";
    }
}
