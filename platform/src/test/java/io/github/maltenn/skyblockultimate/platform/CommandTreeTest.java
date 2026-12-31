package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.core.command.CommandTable;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class CommandTreeTest {
    private final CommandDispatcher<FabricClientCommandSource> dispatcher = new CommandDispatcher<>();
    private final List<String> said = new ArrayList<>();
    private final FabricClientCommandSource source = (FabricClientCommandSource) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[] {FabricClientCommandSource.class}, (self, method, args) -> {
                if (method.getName().equals("sendFeedback")) said.add(((Component) args[0]).getString());
                return null;
            });

    private void ours() {
        dispatcher.register(SbuCommands.build(null));
        dispatcher.register(UpdateCommand.build(null, null, null));
        dispatcher.register(DoublesCommand.build(() -> { }));
        dispatcher.register(DiagnosticsCommand.build(null));
        dispatcher.register(PrivacyCommand.build(null));
    }

    /** Fabric sends a command that stops at a word without an action to Hypixel, which does not know /sbu. */
    @Test
    void noPartOfTheTreeGoesToTheServer() {
        ours();
        var open = new ArrayList<String>();
        walk(dispatcher.getRoot().getChild("sbu"), "/sbu", open);
        assertEquals(List.of(), open);
    }

    private static void walk(CommandNode<FabricClientCommandSource> node, String path, List<String> open) {
        if (node.getCommand() == null) open.add(path);
        for (var child : node.getChildren()) walk(child, path + " " + child.getName(), open);
    }

    @Test
    void anUnfinishedCommandShowsAnExample() throws CommandSyntaxException {
        ours();
        for (String line : List.of("sbu tracker reset", "sbu widget set", "sbu key set 1", "sbu diagnostics search")) {
            said.clear();
            dispatcher.execute(line, source);
            assertEquals(1, said.size(), line);
            assertTrue(said.getFirst().contains("/" + line), said::getFirst);
        }
    }

    /** A word that only stores something for a feature says when that feature is off. */
    @Test
    void everyWordOfAFeatureNamesAFeatureThatExists() {
        ours();
        var features = ServiceLoader.load(ModuleProvider.class).stream().flatMap(p -> p.get().modules().stream())
                .flatMap(module -> module.features().stream()).map(f -> f.id().value()).collect(Collectors.toSet());
        for (String word : List.of("tag", "highlight", "protect", "nav", "radial", "alias", "todo", "log", "tab", "pv",
                "practice", "wiki", "history", "compass", "perf")) {
            String feature = CommandTable.of(word).orElseThrow().feature().orElseThrow().value();
            assertTrue(features.contains(feature), word + " " + feature);
        }
    }
}
