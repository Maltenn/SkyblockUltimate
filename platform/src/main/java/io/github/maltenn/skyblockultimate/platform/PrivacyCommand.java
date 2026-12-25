package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.maltenn.skyblockultimate.platform.net.PrivacyDesk;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** {@code /sbu privacy}: what our online service keeps about the player, in their own hands. */
final class PrivacyCommand {
    private PrivacyCommand() {
    }

    static void register(PrivacyDesk desk) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(build(desk)));
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(PrivacyDesk desk) {
        return CommandTree.finish(ClientCommands.literal("sbu").then(word("privacy", desk, PrivacyDesk::overview)
                .then(word("agree", desk, PrivacyDesk::agree))
                .then(word("export", desk, PrivacyDesk::export))
                .then(word("delete", desk, PrivacyDesk::delete)
                        .then(word("confirm", desk, PrivacyDesk::confirmDelete)))
                .then(word("leaderboard", desk, d -> d.leaderboard(Optional.empty()))
                        .then(word("on", desk, d -> d.leaderboard(Optional.of(true))))
                        .then(word("off", desk, d -> d.leaderboard(Optional.of(false)))))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> word(String word, PrivacyDesk desk,
            Consumer<PrivacyDesk> action) {
        return ClientCommands.literal(word).executes(ctx -> {
            action.accept(desk);
            return 1;
        });
    }
}
