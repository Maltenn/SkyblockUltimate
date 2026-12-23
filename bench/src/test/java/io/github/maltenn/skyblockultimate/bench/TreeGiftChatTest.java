package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TreeGiftChatTest {
    @Test void consecutiveBlocksWithEverydayFilters(@TempDir Path dir) {
        var game = ReplayHarness.withServices(dir, () -> Instant.EPOCH, Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "foraging_2", "Apple", "00000000-0000-0000-0000-000000000001");
        String edge = "▬".repeat(64);
        for (int i = 0; i < 2; i++) {
            assertTrue(send(game, edge).keeps());
            assertTrue(send(game, "  BESTIARY").hide());
            send(game, "  Zombie");
            assertEquals("Bestiary Zombie", send(game, edge).replacement().orElseThrow());
            assertTrue(send(game, edge).keeps());
            send(game, "TREE GIFT");
            send(game, "You helped cut 100% of the Fig Tree.");
            send(game, "+0 rewards gained!");
            assertEquals("Fig Tree · 100% · 0 rewards", send(game, edge).replacement().orElseThrow());
            send(game, "[NPC] Agatha: You reached the SPECIAL Bracket in my contest!");
            send(game, "[NPC] Agatha: You earned a total of 2,506 points!");
            assertTrue(send(game, "[NPC] Agatha: Come see me at Murkwater Loch to claim your rewards!")
                    .replacement().orElseThrow().contains("2506 points"));
        }
        assertEquals(List.of(), game.errors());
    }

    private static Decision send(ReplayHarness game, String line) {
        var decision = game.services().chatFilter().decide(line);
        game.accept(new Facts.Chat(GameText.of(line), false));
        return decision;
    }
}
