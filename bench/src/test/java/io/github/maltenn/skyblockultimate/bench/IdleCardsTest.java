package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Nothing happens, so nothing stands on the screen: every module together with the preset Everything, just after a
 * warp to each island. A card that is up here shows made-up numbers, or says that there is nothing to say.
 */
class IdleCardsTest {
    /** Cards that are for standing somewhere, with the reason. */
    private static final Map<String, String> ALWAYS = Map.of(
            "everyday.sprint", "a small figure beside the hotbar, asked for by Marc",
            "mining.now", "here only: without a game there is no position to read, and the card says so");

    @Test
    void noCardWithoutAnythingToSay(@TempDir Path folder) {
        assertEquals(Map.of(), shown(folder.resolve("plain"), "Purse: 1,204"));
    }

    /** A quest on the scoreboard wakes the slayer features. The Fire pillar card once stood there for the whole quest. */
    @Test
    void aSlayerQuestShowsNoCardOfAFightThatIsNotOn(@TempDir Path folder) {
        for (String boss : List.of("Inferno Demonlord II", "Revenant Horror V", "Voidgloom Seraph IV")) {
            var cards = shown(folder.resolve(boss.substring(0, 4)), "Purse: 1,204",
                    "Slayer Quest", boss, "(240/5,000) Combat XP");
            // The slayer card itself may say that this is the wrong place for the quest.
            cards.values().removeIf(List.of("combat.slayer")::equals);
            assertEquals(Map.of(), cards, boss);
        }
    }

    private static Map<String, List<String>> shown(Path folder, String... sidebar) {
        long[] millis = {Bench.START};
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(millis[0]),
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(game, Presets.EVERYTHING);
        Map<String, List<String>> out = new TreeMap<>();
        int server = 0;
        for (String island : TourScenes.ISLANDS) {
            game.warp("mini" + ++server + "Q", island, "Apple", "00000000-0000-0000-0000-000000000001");
            game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                    Stream.concat(Stream.of("12/14/26 m1A", "Late Winter 14th", "10:40pm", "⏣ Somewhere"), Stream.of(sidebar)).map(GameText::of).toList()));
            for (int i = 0; i < 40; i++) {
                millis[0] += 500;
                game.ticks(10);
                game.hud().frame(Bench.nothing(), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
            }
            List<String> cards = game.hud().drawnRects().keySet().stream().map(id -> id.value())
                    .filter(id -> !id.startsWith("sbu.") && !ALWAYS.containsKey(id)).sorted().toList();
            if (!cards.isEmpty()) out.put(island, cards);
        }
        return out;
    }
}
