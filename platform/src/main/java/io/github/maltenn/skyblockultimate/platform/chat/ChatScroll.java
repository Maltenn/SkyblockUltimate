package io.github.maltenn.skyblockultimate.platform.chat;

import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;

/** Where the chat stands after its lines were laid out again. Both lists have the newest line first. */
public final class ChatScroll {
    private ChatScroll() {}

    /** The place of the line that stood at {@code scroll}, or of the next older one whose message is still there. */
    public static int restore(List<GuiMessage.Line> before, int scroll, List<GuiMessage.Line> after) {
        if (scroll <= 0) return 0;
        for (int i = scroll; i < before.size(); i++) {
            GuiMessage message = before.get(i).parent();
            int first = first(after, message);
            if (first < 0) continue;
            int at = i == scroll ? first + i - first(before, message) : first;
            while (at > first && (at >= after.size() || after.get(at).parent() != message)) at--;
            return at;
        }
        return Math.min(scroll, after.size());
    }

    private static int first(List<GuiMessage.Line> lines, GuiMessage message) {
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).parent() == message) return i;
        return -1;
    }
}
