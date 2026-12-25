package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.core.text.HiddenLines;
import io.github.maltenn.skyblockultimate.core.text.HiddenLines.Group;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** {@code /sbu chat hidden}: what our filters and rules hid lately, by kind, and a way to have a kind back. */
public final class HiddenChat {
    private static final int SHOWN = 10;
    private static final int LINE = 60;

    private HiddenChat() {}

    /** How a kind is called, such as "Chat filter: Warping". */
    public static String name(Group group) {
        String by = feature(group);
        return group.kind().isEmpty() || group.kind().get().name().equals(by) ? by : by + ": " + group.kind().get().name();
    }

    private static String feature(Group group) {
        String owner = group.owner().value();
        return Language.getInstance().getOrDefault("skyblockultimate.feature." + owner,
                owner.equals("core.custom") ? "Your rule" : owner);
    }

    public static int list(HiddenLines hidden, Consumer<Component> reply) {
        List<Group> groups = hidden.groups();
        if (groups.isEmpty()) {
            reply.accept(Component.literal("[SBU] Nothing hidden yet"));
            return 1;
        }
        reply.accept(Component.literal("[SBU] Hidden from chat"));
        for (Group group : groups.subList(0, Math.min(SHOWN, groups.size()))) {
            boolean again = group.kind().isPresent();
            String command = again ? "/sbu chat hidden show " + name(group) : "/sbu settings " + feature(group);
            String last = group.last().strip().replace('\n', ' ');
            reply.accept(Component.literal(name(group) + (group.count() > 1 ? " x" + group.count() : "") + " ")
                    .append(Component.literal(again ? "[Show again]" : "[Settings]").withStyle(style -> style
                            .withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.RunCommand(command))
                            .withHoverEvent(new HoverEvent.ShowText(Component.literal(command)))))
                    .append(Component.literal(" " + (last.length() > LINE ? last.substring(0, LINE).strip() + "..." : last))
                            .withStyle(style -> style.withColor(ChatFormatting.GRAY)
                                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(group.last()))))));
        }
        if (groups.size() > SHOWN) reply.accept(Component.literal("and " + (groups.size() - SHOWN) + " more kinds"));
        return 1;
    }

    /** The newest hidden lines with this in them, or in the name of their kind. */
    public static int find(HiddenLines hidden, String words, Consumer<Component> reply) {
        String part = words.strip().toLowerCase(Locale.ROOT);
        var found = hidden.entries().stream().filter(entry -> entry.text().toLowerCase(Locale.ROOT).contains(part)
                || entry.kind().filter(kind -> kind.name().toLowerCase(Locale.ROOT).contains(part)).isPresent())
                .limit(SHOWN).toList();
        if (found.isEmpty()) {
            reply.accept(Component.literal("[SBU] Nothing hidden with that in it"));
            return 0;
        }
        for (var entry : found.reversed()) reply.accept(Component.literal("[SBU] " + entry.text().strip()));
        return 1;
    }

    /** Shows the named kind from now on. */
    public static int show(HiddenLines hidden, String name, Consumer<Component> reply) {
        for (Group group : hidden.groups()) {
            if (!name(group).toLowerCase(Locale.ROOT).equals(name.strip().toLowerCase(Locale.ROOT))) continue;
            boolean done = hidden.showAgain(group);
            reply.accept(Component.literal("[SBU] " + name(group) + (done ? " shows in chat from now on" : ": see its settings")));
            return done ? 1 : 0;
        }
        reply.accept(Component.literal("[SBU] Nothing hidden by that name"));
        return 0;
    }
}
