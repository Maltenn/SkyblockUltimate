package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.alert.ChatLine;
import io.github.maltenn.skyblockultimate.platform.ui.Words;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * The only place that writes into the player's chat. Every line starts with the mod's name, which says on hover
 * who wrote it; a click there opens the settings of that feature. The click runs our own command on this
 * client, so nothing reaches the server.
 */
public final class OwnChat {
    private static final String NAME = AlertCenter.CHAT_PREFIX.strip();
    private static final String SETTINGS = "/sbu settings ";
    static final String FEATURE_HINT = "Click for its settings";
    static final String RULE_HINT = "Your own rule. Click to edit";
    private static final String EDIT_RULES = "/sbu rule edit";

    private OwnChat() {
    }

    /** Writes a line of a feature, a rule or the mod. Does nothing while there is no player. */
    public static void write(ChatLine line) {
        show(component(line));
    }

    /** Writes a line that comes from the mod itself. */
    public static void mod(String text) {
        write(ChatLine.mod(text));
    }

    public static void show(Component line) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(line);
    }

    /** The same line in gray, for news that needs nothing from the player. */
    public static MutableComponent quiet(ChatLine line) {
        return component(line).withStyle(ChatFormatting.GRAY);
    }

    static MutableComponent component(ChatLine line) {
        var text = Component.literal(line.text());
        if (!line.hover().isEmpty()) {
            text.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(line.hover()))));
        }
        var name = line.rule().isEmpty() ? of(line.feature())
                : name(Component.literal(line.rule()), RULE_HINT, EDIT_RULES);
        var whole = Component.empty().append(name).append(" ").append(text);
        if (!line.button().isEmpty()) {
            whole.append(" ").append(Component.literal("[" + line.button() + "]")
                    .withStyle(style -> style.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent.RunCommand(line.command()))
                            .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to do it")))));
        }
        return whole;
    }

    /** A line with a text of its own style, such as links. An empty feature is the mod itself. */
    public static MutableComponent line(String feature, Component text) {
        return Component.empty().append(of(feature)).append(" ").append(text);
    }

    private static MutableComponent of(String feature) {
        if (feature.isEmpty()) return Component.literal(NAME);
        return name(Component.literal(Words.card("skyblockultimate.feature." + feature, Id.of(feature))), FEATURE_HINT,
                SETTINGS + feature);
    }

    private static MutableComponent name(MutableComponent who, String hint, String command) {
        var hover = Component.empty().append(who).append("\n")
                .append(Component.literal(hint).withStyle(ChatFormatting.GRAY));
        return Component.literal(NAME).withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(hover))
                .withClickEvent(new ClickEvent.RunCommand(command)));
    }

    /** Whether this is the style of our name in front of a line. Its tooltip says all there is to say. */
    public static boolean named(Style style) {
        return style.getClickEvent() instanceof ClickEvent.RunCommand run
                && (run.command().startsWith(SETTINGS) || run.command().equals(EDIT_RULES))
                && style.getHoverEvent() instanceof HoverEvent.ShowText hover
                && (hover.value().getString().endsWith("\n" + FEATURE_HINT)
                        || hover.value().getString().endsWith("\n" + RULE_HINT));
    }
}
