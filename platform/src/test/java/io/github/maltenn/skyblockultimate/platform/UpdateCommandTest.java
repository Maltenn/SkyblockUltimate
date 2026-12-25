package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.Test;

class UpdateCommandTest {
    @Test
    void mergesIntoExistingRootWithoutReplacingCommands() {
        var dispatcher = new CommandDispatcher<FabricClientCommandSource>();
        // Only register the trees. No command handler or game instance is needed.
        var root = dispatcher.register(SbuCommands.build(null));
        var status = root.getChild("status").getCommand();
        assertNotNull(status);
        var original = root.getCommand();
        dispatcher.register(UpdateCommand.build(null, null, () -> {}));
        var merged = dispatcher.getRoot().getChild("sbu");
        assertSame(original, merged.getCommand());
        assertSame(status, merged.getChild("status").getCommand());
        assertNotNull(merged.getChild("update").getCommand());
        assertNotNull(merged.getChild("update").getChild("notes").getCommand());
    }
}
