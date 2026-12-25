package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** {@code /sbu screenshots}, and {@code last} for the newest one large, as the View link in chat opens it. */
final class PicturesCommand {
    static final String LAST = "/sbu screenshots last";

    private PicturesCommand() {}

    /** @param open opens the screen, with the newest picture large or not */
    static void register(Consumer<Boolean> open) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(build(open)));
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(Consumer<Boolean> open) {
        return ClientCommands.literal("sbu").then(ClientCommands.literal("screenshots").executes(ctx -> {
            open.accept(false);
            return 1;
        }).then(ClientCommands.literal("last").executes(ctx -> {
            open.accept(true);
            return 1;
        })));
    }
}
