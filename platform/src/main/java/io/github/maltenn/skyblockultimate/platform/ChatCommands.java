package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import java.util.List;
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

    private static LiteralArgumentBuilder<FabricClientCommandSource> history() {
        return ClientCommands.literal("history")
                .executes(ctx -> ChatHistory.command(false, text -> SbuCommands.reply(ctx, text)))
                .then(ClientCommands.literal("clear")
                        .executes(ctx -> ChatHistory.command(true, text -> SbuCommands.reply(ctx, text))));
    }
}
