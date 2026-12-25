package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Only commit a fold against the same consecutive game components still at the head of chat. */
final class ChatFolds implements ChatFilter.FoldSink {
    private final Component[] recent = new Component[4];
    private Component current;
    Component replacement;
    boolean hidden;

    void clear() {
        Arrays.fill(recent, null);
    }

    void accept(ChatFilterRegistry filters, Component message, String plain) {
        hidden = false;
        current = message;
        filters.fold(plain, this);
        if (hidden || replacement != null) {
            clear();
        } else {
            System.arraycopy(recent, 0, recent, 1, recent.length - 1);
            recent[0] = message;
        }
        current = null;
    }

    @Override
    public boolean apply(List<String> preceding, String clickable, String label) {
        if (hidden || replacement != null || current == null || preceding.size() > recent.length) return false;
        if (preceding.isEmpty()) {
            replacement = summary(current, clickable, label);
            if (replacement == null) return false;
            hidden = label.isEmpty();
            return true;
        }
        if (!(Minecraft.getInstance().gui.hud.getChat() instanceof ChatStyle.View view)) return false;
        var history = view.sbu$messages();
        int size = rows(history, recent, preceding);
        if (size == 0) return false;
        var original = history.getFirst();
        var compact = summary(original.content(), clickable, label);
        if (compact == null) return false;
        var saved = List.copyOf(history.subList(0, size));
        var next = new GuiMessage(original.addedTime(), compact, null, original.source(), original.tag());
        history.subList(0, size).clear();
        if (!label.isEmpty()) history.addFirst(next);
        try {
            view.sbu$refresh();
        } catch (RuntimeException | LinkageError failure) {
            if (!label.isEmpty()) history.removeFirst();
            history.addAll(0, saved);
            view.sbu$refresh();
            throw failure;
        }
        hidden = true;
        return true;
    }

    /** How many of the newest rows are the preceding lines, or 0. A filter may have hidden the blank ones among them. */
    static int rows(List<GuiMessage> history, Component[] recent, List<String> preceding) {
        int used = 0;
        for (int i = 0; i < preceding.size(); i++) {
            String line = preceding.get(preceding.size() - 1 - i);
            var row = used < history.size() ? history.get(used) : null;
            if (row != null && row.content() == recent[i] && row.signature() == null
                    && GameTexts.plain(row.content()).equals(line)) used++;
            else if (!line.isBlank()) return 0;
        }
        return used;
    }

    /** Require one inherited event across the entire link, even when split into coloured runs. */
    static Component summary(Component source, String clickable, String label) {
        int start = GameTexts.plain(source).indexOf(clickable);
        if (start < 0 || clickable.isEmpty()) return null;
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        source.visitUnbounded((style, text) -> {
            ChatFilterHook.splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        Style link = null;
        int end = start + clickable.length();
        int offset = 0;
        for (int i = 0; i < texts.size() && offset < end; i++) {
            offset += texts.get(i).length();
            if (offset <= start) continue;
            Style style = styles.get(i);
            if (style.getClickEvent() == null || link != null && !style.getClickEvent().equals(link.getClickEvent())) {
                return null;
            }
            link = style;
        }
        return link == null || offset < end ? null : Component.literal(label).setStyle(link);
    }
}
