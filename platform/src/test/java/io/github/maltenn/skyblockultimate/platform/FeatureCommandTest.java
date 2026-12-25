package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.ParsedCommandNode;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.Test;

/** Feature words end in one argument node, so they can come and go without a new command tree. */
class FeatureCommandTest {
    private final CommandDispatcher<FabricClientCommandSource> dispatcher = new CommandDispatcher<>();

    private List<String> path(String line) {
        var parse = dispatcher.parse(line, null);
        assertFalse(parse.getReader().canRead(), line);
        assertNotNull(parse.getContext().getCommand(), line);
        return parse.getContext().getNodes().stream().map(ParsedCommandNode::getNode).map(n -> n.getName()).toList();
    }

    @Test
    void builtInWordsWinAndTheRestReachesFeatures() {
        dispatcher.register(SbuCommands.build(null));
        dispatcher.register(UpdateCommand.build(null, null));
        dispatcher.register(DiagnosticsCommand.build(null));
        assertEquals(List.of("sbu", "command"), path("sbu timer start gem run 4m"));
        assertEquals(List.of("sbu", "command"), path("sbu route"));
        assertEquals(List.of("sbu", "settings", "search"), path("sbu settings timers"));
        assertEquals(List.of("sbu", "pause", "minutes"), path("sbu pause 15"));
        assertEquals(List.of("sbu", "update"), path("sbu update"));
        // A feature that owns "chat" gets everything but the mod's own two words there.
        assertEquals(List.of("sbu", "chat", "more"), path("sbu chat find two words"));
        assertEquals(List.of("sbu", "chat"), path("sbu chat"));
        assertEquals(List.of("sbu", "chat", "hidden"), path("sbu chat hidden"));
        assertEquals(List.of("sbu", "chat", "hidden", "show", "kind"), path("sbu chat hidden show Chat filter: Warping"));
        assertEquals(List.of("sbu", "chat", "history", "clear"), path("sbu chat history clear"));
        for (String word : List.of("timer", "route")) {
            assertFalse(dispatcher.getRoot().getChild("sbu").getChildren().stream()
                    .anyMatch(node -> node.getName().equals(word)), word);
        }
    }
}
