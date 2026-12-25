package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every feature's own {@code /sbu <word>} with what a player may type after it: nothing breaks, and nothing reads like Java. */
class TypedCommandsTest {
    private static final List<String> ISLANDS = List.of("hub", "garden", "crystal_hollows", "mining_3", "dungeon",
            "crimson_isle", "rift", "foraging_1", "foraging_2", "combat_3", "dynamic");
    private static final List<String> TYPED = List.of("", "abc", "0", "1", "-1", "1.5", "99999999999999999999", "1e999",
            "NaN", "-", "\"", "\\", "[", "(", "%s", "$1", "\u6f22\u5b57", "\u00e9\u00df\u0130", "\u0663", "\u00a7a",
            "a b c d e f g h", "x".repeat(3000));

    @Test
    void anythingMayBeTyped(@TempDir Path folder) {
        var words = new TreeSet<String>();
        var problems = new ArrayList<String>();
        for (String island : ISLANDS) {
            var game = ReplayHarness.withServices(folder.resolve(island), Instant::now,
                    Bench.modules().toArray(ModuleDescriptor[]::new));
            game.kernel().services().register(ClientMenus.class, (owner, model) -> Optional.empty());
            for (var module : Bench.modules()) {
                for (var feature : module.features()) {
                    game.kernel().settings().set(Setting.toggle(feature.id().value() + ".enabled",
                            feature.enabledByDefault()), true);
                }
            }
            game.kernel().features().refresh();
            game.warp("mini1", island, "Papaya", "00000000-0000-0000-0000-000000000000");
            game.ticks(40);
            var commands = game.services().modCommands();
            for (String word : commands.suggest("")) {
                words.add(word);
                var lines = new LinkedHashSet<String>();
                for (String typed : TYPED) lines.add(word + " " + typed);
                for (String offered : commands.suggest(word + " ")) {
                    for (String typed : TYPED) lines.add(offered + " " + typed);
                }
                for (String line : lines) {
                    commands.suggest(line);
                    String reply = commands.run(line).text();
                    if (reply == null || reply.contains("For input string") || reply.contains("Exception")
                            || reply.contains("null") && !line.contains("null") || reply.endsWith(" failed")) {
                        problems.add(line.substring(0, Math.min(60, line.length())) + " -> " + reply);
                    }
                }
                game.ticks(2);
            }
            game.errors().forEach(error -> problems.add(island + ": " + error));
        }
        assertTrue(words.size() >= 15, words.toString());
        assertEquals(List.of(), problems.stream().distinct().toList());
    }
}
