package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/**
 * Finishes the whole {@code /sbu} tree once every part is registered. Fabric passes a command that stops at a
 * word without an action on to the server, which answers "Unknown command", so such a word shows its usage.
 * A word that only works through a feature says so while that feature is off.
 */
final class CommandTree {
    /** Words whose built-in command stores or asks something that a feature then has to act on. */
    static final Map<String, String> FEATURES = Map.ofEntries(
            Map.entry("tag", "combat.player_tags"), Map.entry("highlight", "combat.mob_highlight"),
            Map.entry("protect", "items.protection"), Map.entry("nav", "everyday.quicknav"),
            Map.entry("radial", "everyday.radial"), Map.entry("alias", "everyday.warp_alias"),
            Map.entry("todo", "everyday.todos"), Map.entry("log", "everyday.collection_log"),
            Map.entry("tab", "everyday.tab_widgets"), Map.entry("pv", "everyday.profile"),
            Map.entry("profile", "everyday.profile"), Map.entry("practice", "dungeons.term_practice"),
            Map.entry("wiki", "items.wiki"), Map.entry("history", "items.price_history"),
            Map.entry("compass", "mining.compass"), Map.entry("perf", "performance.limits"));

    private CommandTree() {
    }

    /** @param off whether the feature with this id is switched off */
    static void complete(CommandDispatcher<FabricClientCommandSource> dispatcher, Predicate<String> off) {
        var sbu = (LiteralCommandNode<FabricClientCommandSource>) dispatcher.getRoot().getChild("sbu");
        LiteralArgumentBuilder<FabricClientCommandSource> root = sbu.createBuilder();
        finish(root, sbu, "/sbu", null, off);
        // Registering a tree again only adds to it: a node that exists takes the new command.
        dispatcher.register(root);
    }

    private static void finish(ArgumentBuilder<FabricClientCommandSource, ?> builder,
            CommandNode<FabricClientCommandSource> node, String path, String feature, Predicate<String> off) {
        Command<FabricClientCommandSource> command = node.getCommand();
        if (command == null) {
            String usage = "[SBU] Usage: " + path + rest(node);
            builder.executes(ctx -> {
                ctx.getSource().sendFeedback(Component.literal(usage));
                return 0;
            });
        } else if (feature != null) {
            builder.executes(ctx -> {
                int result = command.run(ctx);
                if (off.test(feature)) {
                    ctx.getSource().sendFeedback(Component.literal("[SBU] " + feature
                            + " is off. Turn it on: /sbu settings " + feature));
                }
                return result;
            });
        }
        for (var child : node.getChildren()) {
            var next = child.createBuilder();
            finish(next, child, path + " " + name(child),
                    path.equals("/sbu") ? FEATURES.get(child.getName()) : feature, off);
            builder.then(next);
        }
    }

    /** What may follow, down to where there is a choice. */
    private static String rest(CommandNode<FabricClientCommandSource> node) {
        var children = node.getChildren();
        if (children.isEmpty()) return "";
        String next = " " + children.stream().map(CommandTree::name).collect(Collectors.joining("|"));
        return children.size() == 1 ? next + rest(children.iterator().next()) : next;
    }

    private static String name(CommandNode<FabricClientCommandSource> node) {
        return node instanceof LiteralCommandNode ? node.getName() : "<" + node.getName() + ">";
    }
}
