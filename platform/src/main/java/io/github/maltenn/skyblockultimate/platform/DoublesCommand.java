package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** {@code /sbu doubles}: what another SkyBlock mod does too. */
final class DoublesCommand {
    private DoublesCommand() {}

    static void register(Runnable open) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(build(open)));
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(Runnable open) {
        return CommandTree.finish(ClientCommands.literal("sbu").then(ClientCommands.literal("doubles").executes(ctx -> {
            open.run();
            return 1;
        })));
    }
}
