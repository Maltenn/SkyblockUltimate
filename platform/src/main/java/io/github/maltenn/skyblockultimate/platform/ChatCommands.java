package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.maltenn.skyblockultimate.core.text.HiddenLines;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import io.github.maltenn.skyblockultimate.platform.chat.HiddenChat;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** {@code /sbu chat} and every word after it. */
final class ChatCommands {
    private ChatCommands() {
    }

    /** The one place for the words after {@code /sbu chat}: a new one is one more line here. */
    private static List<LiteralArgumentBuilder<FabricClientCommandSource>> words(SkyblockUltimateClient mod) {
        return List.of(
                find(mod),
                hidden(mod),
                history());
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> chat(SkyblockUltimateClient mod) {
        var chat = ClientCommands.literal("chat");
        words(mod).forEach(chat::then);
        return chat;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> find(SkyblockUltimateClient mod) {
        return ClientCommands.literal("find").executes(ctx -> find(mod, ctx, ""))
                .then(ClientCommands.argument("words", StringArgumentType.greedyString())
                        .executes(ctx -> find(mod, ctx, StringArgumentType.getString(ctx, "words"))));
    }

    private static int find(SkyblockUltimateClient mod, CommandContext<FabricClientCommandSource> ctx, String words) {
        if (!ChatHistory.find(words)) {
            SbuCommands.reply(ctx, "Turn on Longer chat history to search the chat.");
            return 0;
        }
        mod.openChat();
        return 1;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> hidden(SkyblockUltimateClient mod) {
        return ClientCommands.literal("hidden")
                .executes(ctx -> HiddenChat.list(lines(mod), ctx.getSource()::sendFeedback))
                .then(ClientCommands.literal("show").then(ClientCommands.argument("kind", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            for (var group : lines(mod).groups()) {
                                String name = HiddenChat.name(group);
                                if (group.kind().isPresent() && name.toLowerCase(Locale.ROOT)
                                        .startsWith(builder.getRemainingLowerCase())) builder.suggest(name);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> HiddenChat.show(lines(mod), StringArgumentType.getString(ctx, "kind"),
                                ctx.getSource()::sendFeedback))))
                .then(ClientCommands.literal("find").then(ClientCommands.argument("words", StringArgumentType.greedyString())
                        .executes(ctx -> HiddenChat.find(lines(mod), StringArgumentType.getString(ctx, "words"),
                                ctx.getSource()::sendFeedback))));
    }

    private static HiddenLines lines(SkyblockUltimateClient mod) {
        return mod.services().chatFilter().hiddenLines();
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> history() {
        return ClientCommands.literal("history")
                .executes(ctx -> ChatHistory.command(false, text -> SbuCommands.reply(ctx, text)))
                .then(ClientCommands.literal("clear")
                        .executes(ctx -> ChatHistory.command(true, text -> SbuCommands.reply(ctx, text))));
    }
}
