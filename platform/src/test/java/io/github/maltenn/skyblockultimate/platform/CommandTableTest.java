package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.core.command.CommandHelp;
import io.github.maltenn.skyblockultimate.core.command.CommandTable;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTagCommand;
import io.github.maltenn.skyblockultimate.features.dungeons.PracticeCommand;
import io.github.maltenn.skyblockultimate.features.everyday.AliasCommand;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionCommand;
import io.github.maltenn.skyblockultimate.features.everyday.NavCommand;
import io.github.maltenn.skyblockultimate.features.everyday.RadialCommand;
import io.github.maltenn.skyblockultimate.features.everyday.TodoCommand;
import io.github.maltenn.skyblockultimate.features.items.RecipeBookCommand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.TreeSet;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Help, answers and tab completion come from {@link CommandTable}: it has to match the real commands. */
class CommandTableTest {
    /** Old words that still work beside the ones help shows, and the button of an offer in chat. */
    private static final List<String> OLD = List.of("do", "profile", "waypoint export", "key import clipboard", "notices dismiss", "compass clear",
            "waypoint import skyblocker", "waypoint import skytils", "waypoint import coleweight", "waypoint import text");

    private final CommandDispatcher<FabricClientCommandSource> dispatcher = new CommandDispatcher<>();

    @BeforeEach
    void register() {
        dispatcher.register(SbuCommands.build(null));
        dispatcher.register(UpdateCommand.build(null, null, () -> { }));
        dispatcher.register(DoublesCommand.build(() -> { }));
        dispatcher.register(DiagnosticsCommand.build(null));
        dispatcher.register(PrivacyCommand.build(null));
    }

    private static void literals(CommandNode<FabricClientCommandSource> node, String path, List<String> out) {
        for (var child : node.getChildren()) {
            if (!(child instanceof LiteralCommandNode<?>)) continue;
            String next = (path + " " + child.getName()).strip();
            out.add(next);
            literals(child, next, out);
        }
    }

    private List<String> literals() {
        var out = new ArrayList<String>();
        literals(dispatcher.getRoot().getChild("sbu"), "", out);
        return out;
    }

    private static boolean inHelp(String path) {
        String[] words = path.split(" ", 2);
        var entry = CommandTable.of(words[0]);
        if (entry.isEmpty() || words.length == 1) return entry.isPresent();
        return entry.get().forms().stream().anyMatch(f -> (String.join(" ", f.fixed()) + " ").startsWith(words[1] + " "));
    }

    @Test
    void everyFixedWordIsInTheHelp() {
        var missing = literals().stream().filter(path -> !inHelp(path) && OLD.stream().noneMatch(path::startsWith)).toList();
        assertEquals(List.of(), missing);
    }

    @Test
    void everyWordInTheHelpExists() throws IOException {
        var words = new TreeSet<>(literals().stream().filter(path -> !path.contains(" ")).toList());
        var added = Pattern.compile("ModCommands\\.class\\)\\.add\\([^,]+,\\s*\"([a-z0-9]+)\"");
        try (var files = Files.walk(Path.of("..", "features"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && f.toString().contains("main")).toList()) {
                var match = added.matcher(Files.readString(file));
                while (match.find()) words.add(match.group(1));
            }
        }
        var own = Pattern.compile("modCommands\\(\\)\\.add\\([^,]+,\\s*\"([a-z0-9]+)\"").matcher(Files.readString(
                Path.of("src/main/java/io/github/maltenn/skyblockultimate/platform/SkyblockUltimateClient.java")));
        while (own.find()) words.add(own.group(1));
        words.remove("profile"); // the same as pv
        words.remove("do"); // the button of an offer in chat
        assertEquals(new TreeSet<>(CommandTable.ALL.stream().map(CommandTable.Entry::word).toList()), words);
    }

    @Test
    void anythingTypedAfterAWordIsAnswered() {
        for (String path : literals()) {
            for (String rest : List.of("", " ?!", " ?! two three")) {
                var parse = dispatcher.parse("sbu " + path + rest, null);
                assertFalse(parse.getReader().canRead(), path + rest);
                assertNotNull(parse.getContext().getLastChild().getCommand(), path + rest);
            }
        }
        for (String half : List.of("", "key set 5", "key remove 5 x", "key move 1 2", "widget set a", "rule add a")) {
            var parse = dispatcher.parse(("sbu " + half).strip(), null);
            assertFalse(parse.getReader().canRead(), half);
            assertNotNull(parse.getContext().getLastChild().getCommand(), half);
        }
    }

    @Test
    void theExamplesReachTheirCommand() {
        for (var entry : CommandTable.ALL) {
            var node = dispatcher.getRoot().getChild("sbu").getChild(entry.word());
            if (node == null) continue;
            for (var form : entry.forms()) {
                String line = "sbu " + entry.word() + " " + (form.open() ? form.example() : form.syntax());
                var nodes = dispatcher.parse(line.strip(), null).getContext().getLastChild().getNodes();
                assertNotEquals(CommandTree.REST, nodes.getLast().getNode().getName(), line);
            }
        }
    }

    @Test
    void theFeatureAndPlaceAreRight() {
        Map<String, FeatureDescriptor> features = new HashMap<>();
        ServiceLoader.load(ModuleProvider.class).forEach(provider -> provider.modules()
                .forEach(module -> module.features().forEach(f -> features.put(f.id().value(), f))));
        var wrong = new ArrayList<String>();
        for (var entry : CommandTable.ALL) {
            if (entry.feature().isEmpty()) continue;
            var feature = features.get(entry.feature().get().value());
            assertNotNull(feature, entry.word());
            var scope = feature.scope();
            boolean anywhere = scope.matches(GameContext.NOWHERE);
            boolean hypixel = scope.matches(new GameContext(true, false, Optional.empty()));
            boolean skyblock = scope.matches(GameContext.skyblock("nowhere_special"));
            String place = anywhere ? "" : hypixel ? "on Hypixel" : skyblock ? "on SkyBlock" : "one island";
            if (place.equals("one island") ? !entry.place().matches("(in|on the) .+") : !place.equals(entry.place())) {
                wrong.add(entry.word() + " works " + place);
            }
        }
        assertEquals(List.of(), wrong);
    }

    /** The commands whose words a feature reads: their examples must do something. */
    @Test
    void theExamplesOfTheListsWork() {
        String todo = TodoCommand.run("", "add fetchur Visit Fetchur").saved();
        String alias = AliasCommand.run("", "", "add cg warp garden").custom();
        String nav = NavCommand.run("", "add farm WHEAT /warp garden", text -> Optional.empty()).saved();
        // The built-in wheel is full: one has to go first.
        String first = RadialCommand.run("", "list", text -> Optional.empty()).message().split("\n")[1].split(" ")[0];
        String space = RadialCommand.run("", "remove " + first, text -> Optional.empty()).saved();
        String radial = RadialCommand.run(space, "add farm WHEAT /warp garden", text -> Optional.empty()).saved();
        for (var entry : CommandTable.ALL) {
            for (var form : entry.forms()) {
                String line = form.open() ? form.example() : form.syntax();
                if (line.equals("edit") || line.equals("import")) continue;
                String input = CommandHelp.translate(entry.word(), line);
                switch (entry.word()) {
                    case "todo" -> assertDoesNotThrow(() -> TodoCommand.run(line.startsWith("add") ? "" : todo, input), line);
                    case "alias" -> assertDoesNotThrow(() -> AliasCommand.run(alias, "", input), line);
                    case "nav" -> assertDoesNotThrow(() -> NavCommand.run(line.startsWith("add") ? "" : nav, input, text -> Optional.empty()), line);
                    case "radial" -> assertDoesNotThrow(
                            () -> RadialCommand.run(line.startsWith("add") ? space : radial, input, text -> Optional.empty()), line);
                    case "tag" -> assertDoesNotThrow(() -> PlayerTagCommand.run("", input), line);
                    case "practice" -> assertEquals("", PracticeCommand.run(input).error(), line);
                    case "recipe" -> assertEquals("", RecipeBookCommand.run(input).error(), line);
                    case "log" -> assertTrue(line.isEmpty() || CollectionCommand.run(input).message() == null
                            || CollectionCommand.run(input).edit() != null, line);
                    default -> { }
                }
            }
        }
    }
}
