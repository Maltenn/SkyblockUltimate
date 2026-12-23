package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.Test;

class PrivacyCommandTest {
    @Test
    void everyWordRunsBesideTheOtherCommands() {
        var dispatcher = new CommandDispatcher<FabricClientCommandSource>();
        var status = dispatcher.register(SbuCommands.build(null)).getChild("status").getCommand();
        dispatcher.register(PrivacyCommand.build(null));
        assertSame(status, dispatcher.getRoot().getChild("sbu").getChild("status").getCommand());
        for (String path : List.of("", " agree", " export", " delete", " delete confirm", " leaderboard", " leaderboard on",
                " leaderboard off")) {
            assertNotNull(dispatcher.findNode(List.of(("sbu privacy" + path).split(" "))).getCommand(), path);
        }
    }
}
