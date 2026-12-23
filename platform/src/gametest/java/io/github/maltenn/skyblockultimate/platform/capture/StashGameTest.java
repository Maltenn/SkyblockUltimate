package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.features.everyday.ChatCompact;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

public final class StashGameTest {
    private StashGameTest() {}

    public static boolean check(Minecraft client, Kernel kernel) {
        var settings = kernel.settings();
        var enabled = ChatCompact.STASH;
        boolean before = settings.get(enabled);
        var chat = client.gui.hud.getChat();
        var view = (ChatStyle.View) chat;
        var filters = (ChatFilterRegistry) kernel.services().get(ChatFilter.class);
        var folds = new ChatFolds();
        var action = new ClickEvent.SuggestCommand("/example");
        int size = view.sbu$messages().size();
        try {
            settings.set(enabled, true);
            for (Component line : List.of(Component.literal(""), Component.literal("You have 2 items stashed away!"),
                    Component.literal("(This totals 2 types of items stashed!)"),
                    Component.literal(">>> ").append(Component.literal("CLICK HERE").withStyle(s -> s.withClickEvent(action)))
                            .append(" to pick them up! <<<"), Component.literal(""))) {
                folds.accept(filters, line, GameTexts.plain(line));
                if (!folds.hidden) chat.addClientSystemMessage(line);
            }
            view.sbu$refresh();
            return folds.hidden && view.sbu$messages().size() == size + 1
                    && view.sbu$messages().getFirst().content().getStyle().getClickEvent() == action;
        } finally {
            settings.set(enabled, before);
            while (view.sbu$messages().size() > size) view.sbu$messages().removeFirst();
            view.sbu$refresh();
        }
    }
}
