package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.core.PerFeature;
import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** @param feature who offers the links, or empty for the mod itself */
record PlatformLinks(String feature) implements Links, PerFeature<Links> {
    @Override
    public Links forFeature(Id id) {
        return new PlatformLinks(id.value());
    }

    @Override
    public void offer(String text, List<Link> links) {
        var line = Component.literal(text);
        for (Link link : links) {
            line.append(" ").append(Component.literal("[" + link.label() + "]").withStyle(style -> style
                    .withClickEvent(new ClickEvent.OpenUrl(link.uri()))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(link.uri().toString())))));
        }
        OwnChat.show(OwnChat.line(feature, line));
    }

    @Override
    public void confirm(Link link) {
        var client = Minecraft.getInstance();
        // Let the command chat close before choosing the return screen.
        client.schedule(() -> ConfirmLinkScreen.confirmLinkNow(client.gui.screen(), link.uri(), false));
    }
}
