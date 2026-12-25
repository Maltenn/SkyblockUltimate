package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.core.command.CommandHelp;
import io.github.maltenn.skyblockultimate.core.update.UpdateNotifier;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/** Adds only a child to the existing local command tree. */
final class UpdateCommand {
    private UpdateCommand() {}

    static void register(UpdateNotifier notifier, Links links, Runnable notes) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(build(notifier, links, notes)));
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(UpdateNotifier notifier, Links links, Runnable notes) {
        return CommandTree.finish(ClientCommands.literal("sbu").then(ClientCommands.literal("update").executes(ctx -> {
            ctx.getSource().sendFeedback(Component.literal("[SBU] " + CommandHelp.sentence(notifier.status())));
            notifier.offer(links);
            return 1;
        }).then(ClientCommands.literal("notes").executes(ctx -> {
            notes.run();
            return 1;
        }))));
    }
}
