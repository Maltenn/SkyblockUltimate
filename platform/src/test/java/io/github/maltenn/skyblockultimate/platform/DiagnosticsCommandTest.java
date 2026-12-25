package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.Test;

class DiagnosticsCommandTest {
    @Test
    void mergesAllThreeCommandTrees() {
        var dispatcher = new CommandDispatcher<FabricClientCommandSource>();
        var root = dispatcher.register(SbuCommands.build(null));
        var status = root.getChild("status").getCommand();
        dispatcher.register(UpdateCommand.build(null, null, null));
        var update = root.getChild("update").getCommand();
        dispatcher.register(DiagnosticsCommand.build(null));
        var merged = dispatcher.getRoot().getChild("sbu");
        assertNotNull(status);
        assertNotNull(update);
        assertSame(status, merged.getChild("status").getCommand());
        assertSame(update, merged.getChild("update").getCommand());
        var command = merged.getChild("diagnostics");
        assertNotNull(command.getCommand());
        assertNotNull(command.getChild("copy").getCommand());
        assertNotNull(command.getChild("copy").getChild("short").getCommand());
        assertNotNull(command.getChild("search").getChild("word").getCommand());
    }
}
