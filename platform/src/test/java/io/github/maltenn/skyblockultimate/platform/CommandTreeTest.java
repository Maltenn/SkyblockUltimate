package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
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
        dispatcher.register(DiagnosticsCommand.build(null));
        dispatcher.register(PrivacyCommand.build(null));
        CommandTree.complete(dispatcher, id -> false);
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
    void anUnfinishedCommandShowsItsUsage() throws CommandSyntaxException {
        ours();
        for (String line : List.of("sbu tracker", "sbu widget set", "sbu key set 1", "sbu diagnostics search")) {
            dispatcher.execute(line, source);
        }
        assertEquals(List.of("[SBU] Usage: /sbu tracker reset <tracker>", "[SBU] Usage: /sbu widget set <name> <text>",
                "[SBU] Usage: /sbu key set <n> <text>", "[SBU] Usage: /sbu diagnostics search <word>"), said);
    }

    @Test
    void aWordSaysWhenItsFeatureIsOff() throws CommandSyntaxException {
        dispatcher.register(ClientCommands.literal("sbu")
                .then(ClientCommands.literal("tag").then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            ctx.getSource().sendFeedback(Component.literal("Tagged"));
                            return 1;
                        })))
                .then(ClientCommands.literal("status").executes(ctx -> 1)));
        var off = new ArrayList<>(List.of("combat.player_tags"));
        CommandTree.complete(dispatcher, off::contains);
        assertEquals(1, dispatcher.execute("sbu tag Player note", source));
        dispatcher.execute("sbu status", source);
        assertEquals(List.of("Tagged", "[SBU] combat.player_tags is off. "
                + "Turn it on: /sbu settings combat.player_tags"), said);
        off.clear();
        said.clear();
        dispatcher.execute("sbu tag Player note", source);
        assertEquals(List.of("Tagged"), said);
    }

    @Test
    void theWordsAndFeaturesExist() {
        ours();
        var features = ServiceLoader.load(ModuleProvider.class).stream().flatMap(p -> p.get().modules().stream())
                .flatMap(module -> module.features().stream()).map(f -> f.id().value()).collect(Collectors.toSet());
        CommandTree.FEATURES.forEach((word, feature) -> {
            assertNotNull(dispatcher.getRoot().getChild("sbu").getChild(word), word);
            assertTrue(features.contains(feature), feature);
        });
    }
}
