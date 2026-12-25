package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.ChatFilters;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Every feature on and every switch that hides, folds or shortens chat turned on: what somebody says is never taken
 * for the server line it quotes, and what the player must see is never hidden. The lines are those of the live
 * recordings and the reference mods' examples in our pattern catalogue.
 */
class ChatSwallowTest {
    private static final Map<String, ChatChannel> SPEAKERS = Map.of(
            "Party > [MVP+] Name: ", ChatChannel.PARTY, "Co-op > Name: ", ChatChannel.PARTY,
            "Guild > ⚔ [MVP++] Name [Em]: ", ChatChannel.GUILD, "Officer > Name [Staff]: ", ChatChannel.GUILD,
            "From [MVP+] Name: ", ChatChannel.PRIVATE, "To Name: ", ChatChannel.PRIVATE,
            "[300] α [MVP+] Name: ", ChatChannel.PUBLIC, "[12] Name: ", ChatChannel.PUBLIC,
            "[NPC] Bazaar Agent: ", ChatChannel.NPC, "[BOSS] Sadan: ", ChatChannel.SYSTEM);
    private static final Set<String> SWITCHES = Set.of("everyday.chat_compact", "fishing.compact_catch",
            "foraging.tree_gifts", "foraging.contest", "foraging.sweep", "combat.arachne", "combat.summons",
            "combat.blaze_daggers", "items.sack_changes", "dungeons.quiz", "garden.pest_profit");

    private long now = Instant.parse("2026-12-14T18:00:00Z").toEpochMilli();

    @Test
    void nobodyIsTakenForTheLineTheyQuote(@TempDir Path folder) throws IOException {
        var problems = new ArrayList<String>();
        for (String island : List.of("hub", "dungeon", "crystal_hollows", "garden", "foraging_2", "combat_1")) {
            var game = game(folder.resolve(island), island);
            game.kernel().settings().set(ChatFilters.ADS_ON, false); // checked by its own test: it reads what players say
            var tabs = new ChatClassifier(game.session().patterns());
            for (String quoted : lines(game)) {
                now += 1;
                SPEAKERS.forEach((speaker, channel) -> {
                    String line = speaker + quoted;
                    Decision decision = game.services().chatFilter().decide(line);
                    if (decision.hide() || decision.replacement().isPresent()) problems.add(island + ": " + line);
                    var kind = tabs.classify(line);
                    if (kind.channel() != channel || channel != ChatChannel.PUBLIC && kind.fold().isPresent()) {
                        problems.add(kind + ": " + line);
                    }
                });
            }
            assertEquals(List.of(), game.errors());
        }
        assertTrue(problems.isEmpty(), problems.size() + " lines, first: " + problems.stream().limit(10).toList());
    }

    @Test
    void whatThePlayerMustSeeIsNeverHidden(@TempDir Path folder) {
        for (String island : List.of("hub", "dungeon", "crystal_hollows", "garden", "foraging_2", "combat_1")) {
            var game = game(folder.resolve(island), island);
            for (var pattern : List.of(ChatPatterns.PARTY_INVITE, ChatPatterns.TRADE_REQUEST, ChatPatterns.FRIEND_REQUEST,
                    ChatPatterns.GUILD_INVITE, ChatPatterns.RARE_DROP, ChatPatterns.WARNING, ChatPatterns.PRIVATE_FROM,
                    ChatPatterns.PRIVATE_TO)) {
                for (String line : pattern.examples()) {
                    if (line.startsWith("☠ Player")) continue; // another player's death has its own filter
                    now += 1;
                    assertFalse(game.services().chatFilter().decide(line).hide(), island + ": " + line);
                }
            }
        }
    }

    /** The separators of a reward block are seen by the fold before "Blank and separator lines" hides them. */
    @Test
    void aRewardBlockFoldsWithBlankLinesHidden(@TempDir Path folder) {
        var filter = game(folder, "crystal_hollows").services().chatFilter();
        String edge = "▬".repeat(64);
        assertTrue(filter.decide(edge).hide());
        for (String line : List.of("  CHEST LOCKPICKED ", "", "  REWARDS", "    Gemstone Powder x537", "")) filter.decide(line);
        assertEquals("Chest · 537 Gemstone Powder", filter.decide(edge).replacement().orElseThrow());
    }

    /** Foraging registers after everyday, and a feature switched off and on registers after all others. */
    @Test
    void laterFoldsStillSeeTheSeparators(@TempDir Path folder) {
        var game = game(folder.resolve("a"), "foraging_2");
        assertEquals("Fig Tree · 100% · 0 rewards", treeGift(game));
        var repeats = game(folder.resolve("b"), "foraging_2");
        repeats.kernel().settings().set(ChatFilters.BLANK_LINES_ON, false);
        assertEquals("Fig Tree · 100% · 0 rewards", treeGift(repeats));
    }

    private String treeGift(ReplayHarness game) {
        var filter = game.services().chatFilter();
        String edge = "▬".repeat(64);
        for (String line : List.of(edge, "TREE GIFT", "You helped cut 100% of the Fig Tree.", "+0 rewards gained!")) {
            now += 1;
            filter.decide(line);
        }
        return filter.decide(edge).replacement().orElse("not folded");
    }

    private ReplayHarness game(Path folder, String island) {
        var modules = Bench.modules();
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), feature -> true,
                modules.toArray(ModuleDescriptor[]::new));
        game.warp("mini1", island, "Apple", "00000000-0000-0000-0000-000000000001");
        for (var category : ChatFilters.CATEGORIES) game.kernel().settings().set(category.setting(), true);
        for (var module : modules) {
            for (var feature : module.features()) {
                if (SWITCHES.contains(feature.id().value())) feature.settings().get().forEach(setting -> on(game, setting));
            }
        }
        game.ticks(20);
        return game;
    }

    @SuppressWarnings("unchecked")
    private static void on(ReplayHarness game, Setting<?> setting) {
        if (setting.defaultValue() instanceof Boolean) game.kernel().settings().set((Setting<Boolean>) setting, true);
    }

    private static Set<String> lines(ReplayHarness game) throws IOException {
        var lines = new LinkedHashSet<String>();
        for (var recording : Bench.recordings(Path.of(System.getProperty("sbu.recordings")))) {
            for (var timed : recording.facts()) {
                if (timed.fact() instanceof Facts.Chat chat && !chat.actionBar()) lines.add(chat.text().plain().strip());
            }
        }
        Stream.concat(game.session().patterns().entries().stream().map(entry -> entry.declared()),
                        ChatFilters.CATEGORIES.stream().flatMap(category -> category.patterns().stream()))
                .filter(pattern -> pattern.key().value().startsWith("chat."))
                .forEach(pattern -> pattern.examples().forEach(line -> lines.add(line.strip())));
        lines.removeIf(line -> line.isBlank() || line.contains("\n"));
        assertTrue(lines.size() > 300, "only " + lines.size() + " lines");
        return lines;
    }
}
